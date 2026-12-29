package com.sqlagent;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.sql.Statement;
import java.util.*;

@RestController
@RequestMapping("/api")
class SqlAgentController {
    record AuthRequest(String name,String email,String password) {}
    record GenerateRequest(String prompt,Long previousQueryId) {}
    record FavoriteRequest(boolean favorite) {}
    private final AuthService auth;
    private final AiService ai;
    private final BusinessDatabase business;
    private final JdbcTemplate db;
    private final StringRedisTemplate redis;
    SqlAgentController(AuthService auth,AiService ai,BusinessDatabase business,JdbcTemplate db,StringRedisTemplate redis){
        this.auth=auth;this.ai=ai;this.business=business;this.db=db;this.redis=redis;
    }
    @GetMapping("/health") Map<String,String> health(){
        db.queryForObject("SELECT 1",Integer.class);
        return Map.of("status","UP");
    }
    @PostMapping("/auth/register") AuthService.Login register(@RequestBody AuthRequest request){
        limit("registration",30);
        return auth.register(request.name,request.email,request.password);
    }
    @PostMapping("/auth/login") AuthService.Login login(@RequestBody AuthRequest request){
        limit("login",60);
        return auth.login(request.email,request.password);
    }
    @GetMapping("/me") AuthService.User me(@RequestHeader(value="Authorization",required=false) String header){return auth.user(auth.require(header));}
    @GetMapping("/status") Map<String,Object> status(@RequestHeader(value="Authorization",required=false) String header){auth.require(header);return ai.status();}
    @GetMapping("/schema") List<BusinessDatabase.Table> schema(@RequestHeader(value="Authorization",required=false) String header){auth.require(header);return business.schema();}
    @PostMapping("/queries") Map<String,Object> generate(@RequestHeader(value="Authorization",required=false) String header,@RequestBody GenerateRequest request){
        long user=auth.require(header);
        limit("generate:"+user,30);
        String prompt=request.prompt==null?"":request.prompt.strip();
        if(prompt.isBlank()||prompt.length()>2000)throw new ApiException(400,"Enter a question of 1–2000 characters.");
        String prev=null;
        if(request.previousQueryId!=null)prev=(String)find(user,request.previousQueryId).get("generated_sql");
        var g=ai.generate(prompt,prev);
        var key=new GeneratedKeyHolder();
        db.update(c->{
            var s=c.prepareStatement("INSERT INTO query_history(user_id,prompt,generated_sql,explanation,source,status) VALUES(?,?,?,?,?,'GENERATED')",Statement.RETURN_GENERATED_KEYS);
            s.setLong(1,user);s.setString(2,prompt);s.setString(3,g.sql());s.setString(4,g.explanation());s.setString(5,g.source());return s;
        },key);
        return find(user,Objects.requireNonNull(key.getKey()).longValue());
    }
    @GetMapping("/queries") List<Map<String,Object>> history(@RequestHeader(value="Authorization",required=false) String header){
        long user=auth.require(header);
        return db.queryForList("SELECT id,prompt,generated_sql,explanation,source,status,execution_ms,favorite,created_at FROM query_history WHERE user_id=? ORDER BY id DESC LIMIT 100",user);
    }
    @PostMapping("/queries/{id}/execute") BusinessDatabase.Result execute(@RequestHeader(value="Authorization",required=false) String header,@PathVariable long id){
        long user=auth.require(header);
        limit("execute:"+user,60);
        var item=find(user,id);
        try{
            var result=business.execute((String)item.get("generated_sql"));
            db.update("UPDATE query_history SET status='SUCCESS',execution_ms=? WHERE id=? AND user_id=?",result.executionMs(),id,user);
            return result;
        }catch(ApiException e){db.update("UPDATE query_history SET status='FAILED' WHERE id=? AND user_id=?",id,user);throw e;}
    }
    @PatchMapping("/queries/{id}/favorite") Map<String,Object> favorite(@RequestHeader(value="Authorization",required=false) String header,@PathVariable long id,@RequestBody FavoriteRequest request){
        long user=auth.require(header);find(user,id);
        db.update("UPDATE query_history SET favorite=? WHERE id=? AND user_id=?",request.favorite,id,user);
        return find(user,id);
    }
    @DeleteMapping("/queries/{id}") Map<String,Boolean> delete(@RequestHeader(value="Authorization",required=false) String header,@PathVariable long id){
        long user=auth.require(header);find(user,id);
        db.update("DELETE FROM query_history WHERE id=? AND user_id=?",id,user);return Map.of("deleted",true);
    }
    private Map<String,Object> find(long user,long id){
        var rows=db.queryForList("SELECT id,prompt,generated_sql,explanation,source,status,execution_ms,favorite,created_at FROM query_history WHERE id=? AND user_id=?",id,user);
        if(rows.isEmpty())throw new ApiException(404,"Query not found.");
        return rows.getFirst();
    }
    private void limit(String key,int max){
        try{
            String k="sqlagent:limit:"+key+":"+System.currentTimeMillis()/60000;
            Long n=redis.opsForValue().increment(k);
            if(n!=null&&n==1)redis.expire(k,Duration.ofMinutes(2));
            if(n==null||n>max)throw new ApiException(429,"Too many requests. Try again in a minute.");
        }catch(ApiException e){throw e;}catch(Exception e){throw new ApiException(503,"Redis rate limiter is unavailable. Check local services.");}
    }
}
