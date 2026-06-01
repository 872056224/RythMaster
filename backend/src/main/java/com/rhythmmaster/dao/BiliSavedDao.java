package com.rhythmmaster.dao;

import com.rhythmmaster.entity.BiliSaved;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BiliSavedDao {

    BiliSaved findByBvid(@Param("bvid") String bvid);

    List<BiliSaved> findAll(@Param("offset") int offset, @Param("limit") int limit);

    int countAll();

    int insert(BiliSaved track);

    int deleteById(@Param("id") Long id);

    int deleteAll();
}
