package com.itguangtou.service;
import com.itguangtou.mapper.VisitRosterMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"community.deadlines.enabled=false","spring.profiles.active=dev"})
@Transactional(isolation=Isolation.READ_COMMITTED)
@EnabledIfEnvironmentVariable(named="SC_ROSTER_IT",matches="1")
class RosterLocalIT {
 @Autowired JdbcTemplate db;
 @Autowired VisitRosterMapper m;
 @Autowired VisitService visits;
 @Autowired SimulationService sim;
 @Test void flow() {
   long shop=860003, worker=860002, project=860004, wx=999888777;
   long user=db.queryForObject("select user_id from tb_house_member where auth_status=2 and house_id=3005 and community_id=1 and deleted=0 and (valid_until is null or valid_until>=current_date) limit 1",Long.class);
   db.update("update tb_care_profile set user_id=? where id=860001",user);
   db.update("update tb_care_staff set shop_id=?,user_id=?,enabled=1,qualification='fixture' where id=860001",shop,wx+1);
   db.update("update tb_care_staff set skills='上门服务,助医,助浴' where id=?",worker);
   db.update("update tb_care_staff set shop_id=?,user_id=?,enabled=1,qualification='fixture' where id=?",shop,wx,worker);
   for(long id:List.of(project,860003L,860016L,860015L)){
     m.apply(1,id,shop);
     m.review(1,id,shop,1,"approved","");
   }
   assertTrue(m.serviceShop(shop));
   assertFalse(m.links(1,shop).isEmpty());
   assertTrue(m.shops(1).stream().anyMatch(a->a.id().equals("860003")));
   assertTrue(visits.workers(1).stream().anyMatch(w->"860003".equals(w.shopId())&&w.shopName()!=null));
   var slot=LocalDate.now().plusDays(8).atTime(10,0);
   m.toggle(project,shop,false);
   assertTrue(visits.options(1,user,project,slot.toLocalDate(),null).hours().isEmpty());
   m.toggle(project,shop,true);
   assertFalse(visits.choices(1,user,project,slot,null,1,1,false,"不限").isEmpty());
   var id=visits.book(1,user,new VisitService.Booking(project,null,3005L,slot,"",false,null,"fixture","13900000000",null,List.of(),null,shop,worker,null));
   assertTrue(visits.choices(1,user,860003,slot,null,1,1,false,"不限").isEmpty());
   assertEquals("860003",sim.payee(1,user,id).id());
   assertTrue(m.appointments(1,shop).stream().noneMatch(v->v.id().equals(id)));
   sim.visit(1,user,new SimulationService.Payment(id,12800,shop));
   assertEquals("assigned",visits.careWorkerDetail(1,wx,id).visit().state());
   assertTrue(m.appointments(1,shop).stream().anyMatch(v->v.id().equals(id)&&v.amount()==12800));
   for(var action:List.of("start","finish"))
     visits.careWorkerAct(1,wx,id,new VisitService.Command(action,null,null,null,null));
   visits.action(1,user,false,id,new VisitService.Command("confirm",null,null,null,null));
   assertEquals("completed",visits.careWorkerDetail(1,wx,id).visit().state());
   var elder=visits.book(1,user,new VisitService.Booking(860016,860001L,null,slot.plusDays(1),"",false,null,null,null,null,List.of(),null,shop,worker,null));
   sim.visit(1,user,new SimulationService.Payment(elder,18000,shop));
   assertEquals("assigned",visits.careWorkerDetail(1,wx,elder).visit().state());
   var bathSlot=slot.plusDays(2);
   var pair=visits.book(1,user,new VisitService.Booking(860015,860001L,null,bathSlot,"",false,null,null,null,null,List.of(),new VisitService.Bath(true,true,"不限"),shop,worker,860001L));
   assertTrue(visits.choices(1,user,860015,bathSlot,860001L,1,1,false,"不限").isEmpty());
   assertTrue(m.active(860001L)>0);
   visits.action(1,user,false,pair,new VisitService.Command("cancel",null,null,null,null));
   assertFalse(visits.choices(1,user,860015,bathSlot,860001L,1,1,true,"不限").isEmpty());
   var free=visits.book(1,user,new VisitService.Booking(860003,null,3005L,bathSlot,"",false,null,"fixture","13900000000",null,List.of(),null,shop,worker,null));
   assertEquals("assigned",visits.careWorkerDetail(1,wx,free).visit().state());
 }
}
