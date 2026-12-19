package com.example.approval.mapper;

import com.example.approval.entity.RefreshToken;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface RefreshTokenMapper {
    void insert(RefreshToken refreshToken);
    RefreshToken findByTokenHash(@Param("tokenHash") String tokenHash);
    int revoke(@Param("id") String id, @Param("revokedAt") LocalDateTime revokedAt);
}
