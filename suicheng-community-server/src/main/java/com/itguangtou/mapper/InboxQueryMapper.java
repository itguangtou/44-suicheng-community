package com.itguangtou.mapper;

import lombok.Data;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InboxQueryMapper {
    @Data class Message {
        private String kind,ref,title,stamp;
    }
    List<Message> inbox(@Param("community") long community,@Param("user") long user,@Param("dev") boolean dev);
}
