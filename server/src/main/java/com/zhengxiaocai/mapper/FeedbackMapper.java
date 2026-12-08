package com.zhengxiaocai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhengxiaocai.entity.Feedback;
import org.apache.ibatis.annotations.Mapper;

/**
 * 问答反馈 Mapper。
 */
@Mapper
public interface FeedbackMapper extends BaseMapper<Feedback> {
}
