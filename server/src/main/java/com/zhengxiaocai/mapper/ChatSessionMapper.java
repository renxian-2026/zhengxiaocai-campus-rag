package com.zhengxiaocai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhengxiaocai.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;

/**
 * 问答会话 Mapper。
 */
@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {
}
