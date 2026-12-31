package com.itguangtou.service;

import com.itguangtou.config.WechatProperties;
import com.itguangtou.controller.ReviewCheckController;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.OperationsQueryMapper;
import com.itguangtou.mapper.ReviewScanMapper;
import com.itguangtou.pojo.entity.OrderReview;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.*;
import org.springframework.mock.env.MockEnvironment;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class ReviewFlowTests {
    private SqlSession session;
    private ReviewScanMapper scans;
    private OperationsQueryMapper queries;
    private ReviewScanService service;
    private final WechatProperties config=new WechatProperties();

    @BeforeEach void setup() throws Exception {
        var source=new UnpooledDataSource("org.h2.Driver","jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL","sa","");
        var c=new Configuration(new Environment("test",new JdbcTransactionFactory(),source));
        c.setMapUnderscoreToCamelCase(true);
        for (var name:List.of("ReviewScanMapper","OperationsQueryMapper")) {
            var path="mapper/"+name+".xml";
            try (var in=getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(in,c,path,c.getSqlFragments()).parse();
            }
        }
        session=new SqlSessionFactoryBuilder().build(c).openSession();
        scans=session.getMapper(ReviewScanMapper.class);
        queries=session.getMapper(OperationsQueryMapper.class);
        config.setAppId("wx-app");
        config.setReviewToken("review-token");
        config.setReviewBaseUrl("https://example.org/api");
        config.setReviewAesKey(Base64.getEncoder().withoutPadding().encodeToString(new byte[32]));
        service=new ReviewScanService(scans,null,null,config,null);
        try (var db=session.getConnection().createStatement()) {
            db.execute("""
                create table tb_shop_application(id bigint, community_id bigint, status varchar);
                create table tb_trade(id varchar,user_id bigint);
                create table tb_shop_order(id varchar,shop_id bigint,trade_id varchar,shop varchar);
                create table tb_order_review(order_id varchar,media_id varchar,photos varchar,visibility varchar,
                    content varchar,stars int,anonymous boolean,tags varchar,reply varchar,reply_visibility varchar,
                    created_at timestamp,handling varchar,handled_at timestamp);
                create table tb_review_scan(media_id varchar,slot int,ticket varchar,trace_id varchar,
                    verdict varchar default 'queued',created_at timestamp default current_timestamp);
                create table tb_review_report(id bigint auto_increment primary key, order_id varchar,reporter bigint,
                    reason varchar,resolved_by bigint,resolved_at timestamp,unique(order_id,reporter));
                insert into tb_shop_application values(1,2,'approved');
                insert into tb_trade values('trade',3);
                insert into tb_shop_order values('o',1,'trade','store');
                insert into tb_order_review(order_id,media_id,photos,visibility,stars) values('o','m','a,b','checking',1)
                """);
        }
    }

    @AfterEach void close() { service.stop(); session.close(); }

    @Test void localDevOnlyAndPresetTags() {
        var env=new MockEnvironment();
        var safety=new ReviewSafety(null,null,env,null,config,scans);
        env.setActiveProfiles("dev");
        assertEquals("approved",safety.screenReview(1,"一般","口味不佳",true));
        assertEquals("approved",safety.screen(1,"谢谢反馈"));
        assertThrows(BusinessException.class,()->safety.screenReview(1,"","新鲜、外部广告",false));
        env.setActiveProfiles("dev","demo");
        assertEquals("pending",safety.screenReview(1,"","新鲜",true));
        env.setActiveProfiles("prod","dev");
        assertEquals("approved",safety.screenReview(1,"","新鲜、服务好",false));
        assertEquals("checking",safety.screenReview(1,"","",true));
        config.setReviewToken("");
        assertEquals("pending",safety.screenReview(1,"","",true));
    }

    private void send() {
        scans.enqueue("m",0,"first");
        scans.enqueue("m",1,"second");
        var jobs=scans.queued();
        assertEquals(2,jobs.size());
        for (var job:jobs) {
            assertEquals(3,job.userId());
            assertEquals(1,scans.claim(job.ticket()));
            assertEquals(0,scans.claim(job.ticket()));
            assertEquals(1,scans.submitted(job.ticket(),"trace"+job.slot()));
        }
    }

    @Test void waitForEveryImageAndIgnoreDuplicates() {
        send();
        assertTrue(service.receive("trace1","pass"));
        assertTrue(service.receive("trace1","risky"));
        assertTrue(queries.storeReviews(2L,1L).isEmpty());
        assertTrue(queries.reviews(2L,1L).isEmpty());
        assertTrue(service.receive("trace0","pass"));
        assertEquals(1,queries.storeReviews(2L,1L).get(0).getStars());
        assertEquals("approved",queries.reviews(2L,1L).get(0).getVisibility());
        assertTrue(service.receive("trace0","review"));
        assertEquals(1,queries.storeReviews(2L,1L).size());
    }

    @Test void timeoutClosesPhotoAccessAndPreventsLatePublication() throws Exception {
        send();
        assertEquals("o",scans.photo("first").orderId());
        try (var db=session.getConnection().createStatement()) {
            db.execute("update tb_order_review set created_at=timestampadd(minute,-11,current_timestamp)");
        }
        service.timeout();
        assertNull(scans.photo("first"));
        service.receive("trace0","pass");
        service.receive("trace1","pass");
        assertEquals("pending",queries.reviews(2L,null).get(0).getVisibility());
    }

    @Test void suspiciousNeverAutoPublishes() {
        send();
        service.receive("trace0","review");
        service.receive("trace1","pass");
        assertEquals("pending",queries.reviews(2L,null).get(0).getVisibility());
        assertEquals(0,scans.finish("m","approved"));
        assertTrue(queries.storeReviews(2L,1L).isEmpty());
    }

    @Test void riskyImageCanBeReplacedAndLateCallbackCannotChangeResubmission() {
        send();
        service.receive("trace0","risky");
        assertEquals("rejected",queries.reviews(2L,null).get(0).getVisibility());
        var retry=new OrderReview().setOrderId("o").setMediaId("next").setVisibility("approved").setStars(5);
        assertEquals(1,queries.resubmit(retry));
        assertEquals(0,queries.resubmit(retry));
        service.receive("trace1","risky");
        assertEquals(5,queries.storeReviews(2L,1L).get(0).getStars());
    }

    @Test void reportDoesNotHideOrCrossCommunities() {
        assertEquals(0,queries.report(2,3,"m","广告引流"));
        scans.finish("m","approved");
        assertEquals(0,queries.report(1,3,"m","广告引流"));
        assertEquals(1,queries.report(2,3,"m","广告引流"));
        assertEquals(0,queries.report(2,3,"m","泄露隐私"));
        var row=queries.reviews(2L,null).get(0);
        assertEquals("广告引流",row.getReports());
        assertNull(queries.reviews(2L,1L).get(0).getReports());
        assertEquals(1,queries.report(2,4,"m","其他不当内容"));
        assertEquals(0,queries.resolveReports(1,8,"o",row.getReportThrough()));
        assertEquals(1,queries.resolveReports(2,8,"o",row.getReportThrough()));
        assertEquals("其他不当内容",queries.reviews(2L,null).get(0).getReports());
        assertEquals(1,queries.storeReviews(2L,1L).size());
    }

    @Test void encryptedCallbackAuthenticatesBodyAndAppId() throws Exception {
        send();
        var controller=new ReviewCheckController(config,service);
        byte[] payload="""
            {"Event":"wxa_media_check","trace_id":"trace0","result":{"suggest":"pass"}}
            """.getBytes(UTF_8);
        byte[] app=config.getAppId().getBytes(UTF_8);
        int size=20+payload.length+app.length;
        int pad=32-size%32;
        var data=ByteBuffer.allocate(size+pad).put(new byte[16]).putInt(payload.length).put(payload).put(app);
        Arrays.fill(data.array(),size,size+pad,(byte)pad);
        var cipher=Cipher.getInstance("AES/CBC/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(new byte[32],"AES"),new IvParameterSpec(new byte[16]));
        String encrypted=Base64.getEncoder().encodeToString(cipher.doFinal(data.array()));
        String now=Long.toString(Instant.now().getEpochSecond());
        String[] parts={config.getReviewToken(),now,"abc",encrypted};
        Arrays.sort(parts);
        String sig=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(String.join("",parts).getBytes(UTF_8)));
        assertEquals(403,controller.callback(sig,now,"abc",Map.of("Encrypt",encrypted+"x")).getStatusCode().value());
        config.setAppId("other");
        assertEquals(403,controller.callback(sig,now,"abc",Map.of("Encrypt",encrypted)).getStatusCode().value());
        config.setAppId("wx-app");
        assertEquals("success",controller.callback(sig,now,"abc",Map.of("Encrypt",encrypted)).getBody());
        service.receive("trace1","pass");
        assertEquals(1,queries.storeReviews(2L,1L).size());
    }
}
