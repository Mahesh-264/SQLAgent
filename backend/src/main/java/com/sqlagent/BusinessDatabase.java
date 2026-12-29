package com.sqlagent;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
class BusinessDatabase {
    record Column(String name,String type,boolean nullable,String key) {}
    record Table(String name,List<Column> columns,List<String> relationships) {}
    record Result(List<String> columns,List<List<Object>> rows,long executionMs,boolean truncated) {}
    private final String url,password;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    BusinessDatabase(@Value("${sqlagent.reader.url}") String url,@Value("${sqlagent.reader.password}") String password,StringRedisTemplate redis,ObjectMapper json){
        this.url=url;this.password=password;this.redis=redis;this.json=json;
    }
    private Connection connect() throws SQLException {
        Connection c=DriverManager.getConnection(url,"sqlagent_reader",password);
        try { c.setReadOnly(true); return c; }
        catch(SQLException e){c.close();throw e;}
    }
    List<Table> schema() {
        String cacheKey="sqlagent:schema:v1";
        try {
            String value=redis.opsForValue().get(cacheKey);
            if(value!=null) return json.readValue(value,json.getTypeFactory().constructCollectionType(List.class,Table.class));
        } catch(Exception ignored) {} // Schema caching is optional.
        List<Table> tables=new ArrayList<>();
        try(Connection c=connect()) {
            var md=c.getMetaData();
            for(String name:new TreeSet<>(SqlGuard.TABLES)) {
                var cols=new ArrayList<Column>();
                var refs=new ArrayList<String>();
                var primary=new HashSet<String>();
                try(var rs=md.getPrimaryKeys(c.getCatalog(),null,name)){
                    while(rs.next()) primary.add(rs.getString("COLUMN_NAME"));
                }
                try(var rs=md.getImportedKeys(c.getCatalog(),null,name)){
                    while(rs.next()) refs.add(rs.getString("FKCOLUMN_NAME")+" -> "+rs.getString("PKTABLE_NAME")+"."+rs.getString("PKCOLUMN_NAME"));
                }
                try(var rs=md.getColumns(c.getCatalog(),null,name,null)){
                    while(rs.next()) {
                        String col=rs.getString("COLUMN_NAME");
                        cols.add(new Column(col,rs.getString("TYPE_NAME"),rs.getInt("NULLABLE")!=DatabaseMetaData.columnNoNulls,primary.contains(col)?"PK":""));
                    }
                }
                if(!cols.isEmpty()) tables.add(new Table(name,cols,refs));
            }
        } catch(SQLException e) { throw new ApiException(503,"Business database unavailable. Check MySQL and reader credentials."); }
        if(tables.size()!=SqlGuard.TABLES.size()) throw new ApiException(503,"Sample schema is incomplete.");
        try{redis.opsForValue().set(cacheKey,json.writeValueAsString(tables),Duration.ofMinutes(10));}catch(Exception ignored){}
        return tables;
    }
    Result execute(String generatedSql) {
        String sql=SqlGuard.validate(generatedSql);
        long start=System.nanoTime();
        try(Connection c=connect(); Statement s=c.createStatement()){
            s.execute("SET SESSION MAX_EXECUTION_TIME=5000");
            s.setQueryTimeout(5);
            s.setMaxRows(201);
            try(ResultSet rs=s.executeQuery(sql)){
                var meta=rs.getMetaData();
                int count=meta.getColumnCount();
                if(count>40) throw new ApiException(422,"Too many result columns.");
                var columns=new ArrayList<String>();
                for(int i=1;i<=count;i++) columns.add(meta.getColumnLabel(i));
                var rows=new ArrayList<List<Object>>();
                boolean truncated=false;
                while(rs.next()){
                    if(rows.size()==200){truncated=true;break;}
                    var row=new ArrayList<Object>();
                    for(int i=1;i<=count;i++){
                        Object v=rs.getObject(i);
                        if(v!=null && !(v instanceof Number) && !(v instanceof Boolean)) {
                            String text=String.valueOf(v);
                            v=text.length()>2000?text.substring(0,2000):text;
                        }
                        row.add(v);
                    }
                    rows.add(row);
                }
                return new Result(columns,rows,(System.nanoTime()-start)/1_000_000,truncated);
            }
        }catch(SQLException e){throw new ApiException(422,"Database rejected the SELECT or it timed out. Rephrase the question or regenerate SQL.");}
    }
}
