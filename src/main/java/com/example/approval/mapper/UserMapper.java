package com.example.approval.mapper;

import com.example.approval.entity.AppUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserMapper {
    AppUser findByLoginId(@Param("loginId") String loginId);
    AppUser findById(@Param("id") String id);
    int countActiveByIds(@Param("ids") List<String> ids);
}
