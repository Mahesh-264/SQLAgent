package com.sqlagent;

import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import java.util.*;
import java.util.regex.*;

/** Conservative read-only policy for the built-in company dataset.
 * Database grants and execution limits are independent enforcement layers.
 */
final class SqlGuard {
    static final Set<String> TABLES=Set.of("employees","departments","projects","employee_projects");
    private static final Set<String> DENIED=Set.of(
      "INSERT","UPDATE","DELETE","DROP","ALTER","CREATE","TRUNCATE","REPLACE","GRANT","REVOKE",
      "CALL","EXECUTE","PREPARE","DEALLOCATE","SET","USE","SHOW","DESCRIBE","EXPLAIN","HANDLER",
      "INTO","OUTFILE","DUMPFILE","LOAD","LOCK","UNLOCK","PROCEDURE","FOR","SHARE","KILL",
      "UNION","INTERSECT","EXCEPT","WITH","RECURSIVE","WINDOW","OVER","SQL_CALC_FOUND_ROWS",
      "INFORMATION_SCHEMA","PERFORMANCE_SCHEMA","MYSQL","SYS","SQLAGENT_DB","COMPANY_DB",
      "SLEEP","BENCHMARK","LOAD_FILE","GET_LOCK","RELEASE_LOCK","MASTER_POS_WAIT","WAIT_FOR_EXECUTED_GTID_SET"
    );
    private static final Set<String> FUNCTIONS=Set.of("COUNT","SUM","AVG","MIN","MAX","ROUND","ABS",
      "LOWER","UPPER","LENGTH","CHAR_LENGTH","CONCAT","COALESCE","IFNULL","NULLIF","YEAR","MONTH","DAY",
      "DATE","DATEDIFF","CURDATE","CURRENT_DATE","NOW","FORMAT","TRIM","CEIL","FLOOR","CAST",
      "IN","EXISTS","AS","FROM","JOIN","ON","AND","OR","NOT","HAVING","WHERE","SELECT","BY","WHEN","ELSE","THEN");
    private static final Pattern TOKENS=Pattern.compile("'(?:[^'\\\\]|'')*'|[A-Za-z_][A-Za-z0-9_]*|[0-9]+(?:\\.[0-9]+)?|<=|>=|<>|!=|[(),.*+/%=<>-]|\\s+");
    private SqlGuard(){}
    static String validate(String raw) {
        if(raw==null || raw.isBlank() || raw.length()>5000) reject();
        String sql=raw.strip();
        if(sql.endsWith(";")) sql=sql.substring(0,sql.length()-1).strip();
        if(!sql.matches("(?is)^SELECT\\s+.+") || sql.contains("--") || sql.contains("/*") || sql.contains("*/") || sql.contains("#") || sql.contains("\\") || sql.contains(";")) reject();
        Matcher matcher=TOKENS.matcher(sql);
        int last=0;
        var tokens=new ArrayList<String>();
        while(matcher.find()) {
            if(matcher.start()!=last) reject();
            last=matcher.end();
            String token=matcher.group();
            if(!token.isBlank()) tokens.add(token);
        }
        if(last!=sql.length()) reject();
        for(int i=0;i<tokens.size();i++) {
            String token=tokens.get(i);
            if(token.startsWith("'")) continue;
            String word=token.toUpperCase(Locale.ROOT);
            if(DENIED.contains(word)) reject();
            if(word.matches("[A-Z_][A-Z0-9_]*") && i+1<tokens.size() && tokens.get(i+1).equals("(") && !FUNCTIONS.contains(word)) reject();
        }
        try {
            var statement=CCJSqlParserUtil.parse(sql);
            if(!(statement instanceof Select)) reject();
            var tables=new TablesNamesFinder().getTableList(statement);
            if(tables.isEmpty() || tables.stream().anyMatch(t->!TABLES.contains(t.toLowerCase(Locale.ROOT)))) reject();
        } catch(ApiException e) { throw e; }
        catch(Exception e) { throw new ApiException(422,"SQL could not be parsed safely. Try rephrasing your question."); }
        return sql;
    }
    private static void reject() { throw new ApiException(422,"SQL blocked: only a single supported SELECT on the sample business tables is allowed."); }
}
