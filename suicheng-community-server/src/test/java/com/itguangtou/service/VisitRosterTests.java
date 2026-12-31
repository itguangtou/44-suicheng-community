package com.itguangtou.service;

import com.itguangtou.mapper.VisitRosterMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VisitRosterTests {
    @Test void overlapsEitherPersonButNotAdjacentSlots() {
        var start=LocalDateTime.of(2030,1,7,10,0);
        var busy=List.of(new VisitRosterMapper.Occupation("1","2",start,90));
        for(String id:List.of("1","2")) {
            assertFalse(VisitRoster.available(id,"1",8,18,start.minusMinutes(30),60,busy));
            assertFalse(VisitRoster.available(id,"1",8,18,start.plusMinutes(89),60,busy));
            assertTrue(VisitRoster.available(id,"1",8,18,start.plusMinutes(90),60,busy));
            assertTrue(VisitRoster.available(id,"1",8,18,start.minusHours(1),60,busy));
        }
        assertTrue(VisitRoster.available("3","1",8,18,start,60,busy));
    }
    @Test void entireAppointmentMustFitShift() {
        var start=LocalDateTime.of(2030,1,7,10,0);
        assertFalse(VisitRoster.available("1","234",8,18,start,60,List.of()));
        assertFalse(VisitRoster.available("1","1",11,18,start,60,List.of()));
        assertFalse(VisitRoster.available("1","1",8,11,start,61,List.of()));
        assertTrue(VisitRoster.available("1","1",8,11,start,60,List.of()));
    }
}
