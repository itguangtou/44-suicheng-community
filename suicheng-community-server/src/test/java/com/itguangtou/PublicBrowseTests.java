package com.itguangtou;

import com.itguangtou.enums.EnableStatusEnum;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:browse;MODE=MySQL", "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.sql.init.mode=never", "community.deadlines.enabled=false"
})
class PublicBrowseTests {
    @MockitoBean CommunityService communities;
    @MockitoBean VisitService visits;
    @MockitoBean CatalogService catalog;
    @MockitoBean NoticeService notices;
    @MockitoBean OperationsService operations;

    @Test
    void guestReadOnly(@Autowired WebApplicationContext context) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        Community community = new Community();
        community.setStatus(EnableStatusEnum.ENABLED);
        when(communities.getById(1L)).thenReturn(community);
        when(visits.items(1L)).thenReturn(List.of(
            new VisitService.Item("1","家政","保洁",100,30,1,"",false,true),
            new VisitService.Item("2","家政","停用",100,30,1,"",false,false)));
        mvc.perform(get("/public/care/items?communityId=1"))
            .andExpect(jsonPath("$.data[0].name").value("保洁")).andExpect(jsonPath("$.data[1]").doesNotExist());
        for (String path : List.of("/catalog/products","/operations/storefront/3","/notices"))
            mvc.perform(get("/public"+path+"?communityId=1")).andExpect(jsonPath("$.code").value(200));
        verify(catalog).products(1L,null,true);
        verify(operations).storefront(1L,3L);
        for (String path : List.of("/catalog/mine","/care/visits","/house/my","/notices"))
            mvc.perform(get(path)).andExpect(jsonPath("$.code").value(401));
    }
}
