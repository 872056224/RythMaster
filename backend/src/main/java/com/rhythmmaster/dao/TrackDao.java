package com.rhythmmaster.dao;

import com.rhythmmaster.entity.Track;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrackDao {

    Track findByTrackId(@Param("trackId") String trackId);

    Track findByBvid(@Param("bvid") String bvid);

    List<Track> findAll(@Param("offset") int offset, @Param("limit") int limit);

    int countAll();

    List<Track> search(@Param("keyword") String keyword, @Param("offset") int offset, @Param("limit") int limit);

    int countSearch(@Param("keyword") String keyword);

    List<Track> searchByAuthor(@Param("author") String author, @Param("offset") int offset, @Param("limit") int limit);

    int insertTrack(Track track);

    int updateTrack(Track track);

    int deleteTrack(@Param("id") Long id);

    int deleteAll();
}
