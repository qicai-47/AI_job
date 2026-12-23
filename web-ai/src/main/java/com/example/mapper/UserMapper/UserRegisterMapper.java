package com.example.mapper.UserMapper;

import com.example.pojo.User;
import org.apache.ibatis.annotations.*;
import org.apache.ibatis.annotations.Param;

/**
 * 用户注册数据访问接口
 */
@Mapper
public interface UserRegisterMapper {

    /**
     * 根据用户名查询用户（检查用户名是否重复）
     * @param username 用户名
     * @return 用户对象
     */
    @Select("SELECT * FROM user WHERE username = #{username}")
    User findByUsername(@Param("username") String username);

    /**
     * 保存新用户
     * @param user 用户信息
     * @return 影响的行数
     */
    @Insert("INSERT INTO user (username, password, email) VALUES (#{username}, #{password}, #{email})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int save(User user);

    /**
     * 根据邮箱查询用户
     * @param email 邮箱地址
     * @return 用户对象
     */
    @Select("SELECT * FROM user WHERE email = #{email}")
    User findByEmail(@Param("email") String email);

    /**
     * 更新密码
     * @param id 用户 ID
     * @param password 新密码
     * @return 影响的行数
     */
    @Update("UPDATE user SET password = #{password} WHERE id = #{id}")
    int updatePassword(@Param("id") Integer id, @Param("password") String password);

    /**
     * 根据 ID 查询用户
     * @param id 用户 ID
     * @return 用户对象
     */
    @Select("SELECT * FROM user WHERE id = #{id}")
    User findByUserId(@Param("id") Integer id);

    /**
     * 更新用户角色
     * @param user 用户信息（包含 id 和 role）
     * @return 影响的行数
     */
    @Update("UPDATE user SET role = #{role} WHERE id = #{id}")
    int updateUserRole(User user);
}
