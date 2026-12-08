package com.zhengxiaocai.ai.tool;

import com.zhengxiaocai.ai.service.QwenResponsesService;
import com.zhengxiaocai.ai.service.WebFetchService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 实时信息与计算类 AI 工具。
 *
 * <p>两个能力分属两条协议链路：{@link QwenResponsesService}（Responses 协议，搜索/正文/代码解释）
 * 与 {@link WebFetchService}（Anthropic 协议，指定 URL 抓取）。</p>
 */
@Component
public class RealtimeTools {

    private final QwenResponsesService qwenResponsesService;
    private final WebFetchService webFetchService;

    public RealtimeTools(QwenResponsesService qwenResponsesService, WebFetchService webFetchService) {
        this.qwenResponsesService = qwenResponsesService;
        this.webFetchService = webFetchService;
    }

    /**
     * 联网检索实时信息、提取网页正文，或执行数据分析与计算。
     *
     * @param question 需要检索或计算的问题
     * @return 检索与计算结果的文字说明
     */
    @Tool(description = """
            联网检索实时信息或执行数据分析计算。适用于知识库之外的实时问题（天气、新闻、股价、汇率、
            最新政策等），以及需要精确计算、数据统计、生成图表的任务。内部会联网搜索并提取网页正文，
            必要时运行 Python 代码。当用户问题涉及实时数据、当前时间或复杂计算时，必须调用本工具，
            不要凭记忆编造实时信息。""")
    public String realtimeResearch(
            @ToolParam(description = "需要检索或计算的问题，请描述清楚具体要查什么") String question) {
        return qwenResponsesService.ask(question);
    }

    /**
     * 抓取指定网址的网页正文并按需提炼。
     *
     * @param url    完整网址
     * @param prompt 提炼要求，可为空
     * @return 页面内容的提炼结果
     */
    @Tool(description = """
            抓取指定网址的网页正文并按需提炼。当用户直接给出链接，或需要阅读某个具体页面
            （公告、制度原文、外部文章、新闻详情等）时调用。url 必须是完整的 http:// 或 https:// 地址。""")
    public String webFetch(
            @ToolParam(description = "要抓取的完整网址，必须以 http:// 或 https:// 开头") String url,
            @ToolParam(description = "希望从页面提炼什么内容，例如总结要点、查找某项条款；可为空", required = false) String prompt) {
        return webFetchService.fetch(url, prompt);
    }
}
