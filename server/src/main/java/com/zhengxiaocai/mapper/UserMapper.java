package com.zhengxiaocai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhengxiaocai.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * 学生用户表 Mapper。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
