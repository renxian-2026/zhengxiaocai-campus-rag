package com.zhengxiaocai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhengxiaocai.entity.ChatMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * 问答消息 Mapper。
 */
@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {
}
