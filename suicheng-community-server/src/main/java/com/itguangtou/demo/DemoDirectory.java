package com.itguangtou.demo;

import com.itguangtou.enums.ResultCodeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.demo.DemoCatalogs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

@Service
@Profile("demo & dev & !prod")
public class DemoDirectory {
    public record Persona(String key,String label,String type,long principal) {}
    static final List<Persona> ROLES=List.of(
        new Persona("owner","已认证业主","MP",900001),new Persona("elder","长者本人","MP",920001),
        new Persona("family","授权家属","MP",900002),new Persona("other","同区其他住户","MP",900003),
        new Persona("shopA","鲜果店主","MP",910001),new Persona("shopB","餐饮店主","MP",910002),
        new Persona("staff","物业工作台","MP",900004),new Persona("field","工程员工","MP",900009),
        new Persona("guest","未认证住户","MP",900006),new Persona("pending","待审核住户","MP",900007),
        new Persona("applicant","待入驻商家","MP",900008),new Persona("unbound","待绑定员工","MP",900010),
        new Persona("neighbor","西苑对照住户","MP",900005),new Persona("manager","物业经理","PC",1001),
        new Persona("finance","财务结算","PC",1004),new Persona("repair","工程主管","PC",1005),
        new Persona("service","社区客服","PC",1003),new Persona("operator","社区运营","PC",1002),
        new Persona("managerB","西苑经理","PC",1101));
    public record Login(String name,String password,String type,String role,Boolean agreed) {}
    public record Issue(String label,String purpose,Integer days,String batch,List<String> roles) {}
    public record Account(String name,boolean enabled,List<String> roles) {}
    public record Batch(String id,String label,String purpose,int version,String expires,List<Account> accounts) {}
    public record Credential(String name,String password,String batch) {}
    public record Ticket(String token,String account,String batch,String label,String purpose,String role,
                         List<Persona> choices,String expires,int version) {}
    public record Session(String account,String batch,String label,String purpose,String catalog,int generation,
                          int version,Persona persona,Instant expires) {}
    private static final String ADMIN="supervisor";
    private static final SecureRandom RANDOM=new SecureRandom();
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final DemoCatalogs catalogs;
    private final PasswordEncoder encoder;
    private final String ownerHash;
    private final Map<String,Instant> ownerSessions = new HashMap<>();
    private int failures;
    private Instant locked=Instant.EPOCH;

    DemoDirectory(DemoCatalogs catalogs,PasswordEncoder encoder,@Value("${SC_DEMO_OPERATOR_PASSWORD}") String password){
        if(password.length()<16 || password.length()>64)throw new IllegalArgumentException("请为演示负责人配置独立的随机口令");
        this.catalogs=catalogs;
        this.db=catalogs.directory();
        this.tx=new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(db.getDataSource())));
        this.encoder=encoder;
        this.ownerHash=encoder.encode(password);
    }
    private static String random(int size){
        var bytes=new byte[size];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    private static String hash(String raw) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static void check(boolean ok,String message){if(!ok)throw new BusinessException(message);}
    static BusinessException expired(){return new BusinessException(ResultCodeEnum.UNAUTHORIZED);}
    private void audit(String name,String op,String target){
        db.update("INSERT INTO demo_audit(actor,operation,target) VALUES(?,?,?)",name,op,target);
    }
    private List<String> keys(String name){
        return db.queryForList("SELECT persona FROM demo_identity WHERE account=?",String.class,name);
    }
    private List<Persona> roles(String name,String type){
        List<String> keys=keys(name);
        return ROLES.stream().filter(r->r.type.equals(type)&&keys.contains(r.key)).toList();
    }
    public synchronized Session require(String token) {
        if(!token.startsWith("D1.")) throw expired();
        var result=db.query("""
            SELECT a.name,b.id,b.label,b.purpose,b.catalog_name,b.version,a.version,s.persona,LEAST(s.expires,b.expires)
            FROM demo_session s JOIN demo_account a ON a.name=s.account AND a.version=s.account_version
            JOIN demo_batch b ON b.id=a.batch_id AND b.version=s.batch_version
            JOIN demo_identity i ON i.account=s.account AND i.persona=s.persona
            WHERE s.digest=? AND a.enabled=1 AND s.expires>NOW() AND b.expires>NOW()
            """,(rs,n)->new Session(rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),
                rs.getInt(6),rs.getInt(7),persona(rs.getString(8)),rs.getTimestamp(9).toInstant()),hash(token));
        if(result.size()!=1)throw expired();
        return result.get(0);
    }
    private static Persona persona(String key) {
        return ROLES.stream().filter(r->r.key.equals(key)).findFirst().orElseThrow(DemoDirectory::expired);
    }
    private void supervisor(String token){
        if(!ownerSessions.getOrDefault(hash(token),Instant.EPOCH).isAfter(Instant.now()))throw expired();
    }
    private static String date(Instant time){return time.toString();}
    public synchronized Ticket login(Login form) {
        final String invalid="账号或口令无效，或已过期。连续输错 5 次后请等待 10 分钟";
        String name=form.name==null?"":form.name.trim().toLowerCase(Locale.ROOT);
        check(name.matches("[a-z0-9_-]{5,48}") && form.password!=null && form.password.length()<=64,invalid);
        if(ADMIN.equals(name) && "ADMIN".equals(form.type)){
            check(Instant.now().isAfter(locked),invalid);
            if(!encoder.matches(form.password,ownerHash)){
                if(++failures>=5){failures=0; locked=Instant.now().plusSeconds(600);}
                throw new BusinessException(invalid);
            }
            failures=0;
            String t="DA."+random(32);
            Instant end=Instant.now().plusSeconds(3600);
            ownerSessions.values().removeIf(i->i.isBefore(Instant.now()));
            ownerSessions.put(hash(t),end);
            audit(ADMIN,"login",ADMIN);
            return new Ticket(t,name,"","","admin","supervisor",ROLES,date(end),1);
        }
        check(Boolean.TRUE.equals(form.agreed),"请确认演示数据使用说明");
        var values=db.queryForList("""
           SELECT a.password_hash FROM demo_account a JOIN demo_batch b ON b.id=a.batch_id
           WHERE a.name=? AND a.enabled=1 AND b.expires>NOW() AND (a.locked_until IS NULL OR a.locked_until<=NOW())
           """,String.class,name);
        check(values.size()==1,invalid);
        if(!encoder.matches(form.password,values.get(0))){
            db.update("""
                UPDATE demo_account SET locked_until=IF(failures>=4,NOW()+INTERVAL 10 MINUTE,NULL),
                failures=IF(failures>=4,0,failures+1) WHERE name=?
                """,name);
            audit(name,"login-denied",name);
            throw new BusinessException(invalid);
        }
        db.update("UPDATE demo_account SET failures=0,locked_until=NULL WHERE name=?",name);
        return tx.execute(status->grant(name,form.type,form.role));
    }
    private Ticket grant(String name,String type,String key){
        List<Persona> candidates=roles(name,type);
        Persona selected=candidates.stream().filter(v->key==null||key.isBlank()||v.key.equals(key)).findFirst()
                .orElseThrow(()->new BusinessException("此账号未获该端或身份的使用权限"));
        String token="D1."+random(32);
        db.update("DELETE FROM demo_session WHERE expires<=NOW()");
        check(db.update("""
            INSERT INTO demo_session(digest,account,persona,batch_version,account_version,expires)
            SELECT ?,a.name,?,b.version,a.version,LEAST(b.expires,NOW()+INTERVAL 8 HOUR)
            FROM demo_account a JOIN demo_batch b ON b.id=a.batch_id WHERE a.name=? AND a.enabled=1 AND b.expires>NOW()
            """,hash(token),selected.key,name)==1,"请重新登录");
        audit(name,"enter",selected.key);
        return current(token);
    }
    public Ticket current(String token){
        var s=require(token);
        return new Ticket(token,s.account,s.batch,s.label,s.purpose,s.persona.key,
                roles(s.account,s.persona.type),date(s.expires),s.generation);
    }
    public synchronized Ticket change(String token,String role){
        var s=require(token);
        check(role!=null&&!role.isBlank(),"请选择身份");
        return tx.execute(status->{
            if(db.update("DELETE FROM demo_session WHERE digest=?",hash(token))!=1)throw expired();
            return grant(s.account,s.persona.type,role);
        });
    }
    public synchronized void exit(String token){
        if(ownerSessions.remove(hash(token))!=null)return;
        var session=require(token);
        db.update("DELETE FROM demo_session WHERE digest=?",hash(token));
        audit(session.account,"exit",session.persona.key);
    }
    public synchronized List<Batch> list(String token){
        supervisor(token);
        return db.query("SELECT id,label,purpose,version,expires FROM demo_batch WHERE owner=? ORDER BY created DESC",
            (rs,n)->new Batch(rs.getString(1),rs.getString(2),rs.getString(3),rs.getInt(4),date(rs.getTimestamp(5).toInstant()),
                db.query("SELECT name,enabled FROM demo_account WHERE batch_id=?",
                    (a,i)->new Account(a.getString(1),a.getBoolean(2),keys(a.getString(1))),rs.getString(1))),ADMIN);
    }
    public List<String> active(){
        return db.queryForList("SELECT catalog_name FROM demo_batch b WHERE expires>NOW() AND EXISTS (SELECT 1 FROM demo_account a WHERE a.batch_id=b.id AND a.enabled=1)",String.class);
    }
    public synchronized Credential issue(String token,Issue request) throws Exception {
        supervisor(token);
        boolean create=request.batch==null || request.batch.isBlank();
        boolean review="review".equals(request.purpose);
        check(review || "internal".equals(request.purpose),"请选择批次用途");
        check(request.roles!=null && !request.roles.isEmpty() && request.roles.stream().allMatch(key->
                ROLES.stream().anyMatch(r->r.key.equals(key)&&(!review||r.type.equals("MP")))),"请选择允许的身份");
        String id=create?UUID.randomUUID().toString().substring(0,12):request.batch;
        if(create){
            check(request.label!=null&&!request.label.isBlank()&&request.label.length()<=50,"需填写批次名称");
            check(request.days!=null && request.days>=1 && request.days<=90,"有效期为 1 至 90 天");
        } else {
            check(!review && db.queryForObject("SELECT COUNT(*) FROM demo_batch WHERE id=? AND owner=? AND purpose='internal' AND expires>NOW()",
                    Integer.class,id,ADMIN)==1,"仅允许加入有效的内部批次");
        }
        String catalog=create?catalogs.create():null;
        String name=(review?"review-":"test-")+random(9).toLowerCase(Locale.ROOT);
        String password=random(15);
        return tx.execute(status->{
            if(create)db.update("INSERT INTO demo_batch(id,label,purpose,owner,catalog_name,expires) VALUES(?,?,?,?,?,?)",
                id,request.label,request.purpose,ADMIN,catalog,Timestamp.from(Instant.now().plusSeconds(86400L*request.days)));
            db.update("INSERT INTO demo_account(name,batch_id,password_hash) VALUES(?,?,?)",name,id,encoder.encode(password));
            for(String key:new HashSet<>(request.roles))
                db.update("INSERT INTO demo_identity(account,persona) VALUES(?,?)",name,key);
            audit(ADMIN,"issue",name);
            return new Credential(name,password,id);
        });
    }
    public synchronized Credential manage(String token,String name,String action){
        supervisor(token);
        check(Set.of("disable","enable","rotate").contains(action),"操作无效");
        var ids=db.queryForList("SELECT a.batch_id FROM demo_account a JOIN demo_batch b ON b.id=a.batch_id WHERE a.name=? AND b.owner=?",String.class,name,ADMIN);
        check(ids.size()==1,"账号不存在");
        String password="rotate".equals(action)?random(15):null;
        return tx.execute(status->{
            if(password!=null)db.update("UPDATE demo_account SET password_hash=?,failures=0,locked_until=NULL,version=version+1 WHERE name=?",encoder.encode(password),name);
            else db.update("UPDATE demo_account SET enabled=?,version=version+1 WHERE name=?","enable".equals(action),name);
            db.update("DELETE FROM demo_session WHERE account=?",name);
            audit(ADMIN,action,name);
            return new Credential(name,password,ids.get(0));
        });
    }
    public record Impact(int version,int accounts,long records) {}
    public synchronized Impact reset(String token,String id,Integer version) throws Exception {
        boolean admin=token.startsWith("DA.");
        String actor=ADMIN;
        if(admin) supervisor(token);
        else {
            Session s=require(token);
            check("review".equals(s.purpose) && s.batch.equals(id),"无权重置该批次");
            actor=s.account;
        }
        var catalogsForBatch=db.queryForList("SELECT catalog_name FROM demo_batch WHERE id=? AND owner=? AND expires>NOW() AND purpose=?",
            String.class,id,ADMIN,admin?"internal":"review");
        check(catalogsForBatch.size()==1,"仅能重置自己的有效演示空间");
        String old=catalogsForBatch.get(0);
        var info=new Impact(db.queryForObject("SELECT version FROM demo_batch WHERE id=?",Integer.class,id),
            db.queryForObject("SELECT COUNT(*) FROM demo_account WHERE batch_id=?",Integer.class,id),catalogs.records(old));
        if(version==null)return info;
        check(version==info.version,"批次已变化，请刷新后重新确认");
        String replacement=catalogs.create();
        final String by=actor;
        tx.executeWithoutResult(status->{
            check(db.update("UPDATE demo_batch SET catalog_name=?,version=version+1 WHERE id=? AND version=?",replacement,id,version)==1,"批次已变化");
            db.update("DELETE FROM demo_session WHERE account IN (SELECT name FROM demo_account WHERE batch_id=?)",id);
            audit(by,"reset",id);
        });
        return info;
    }
}
