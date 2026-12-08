package com.zhengxiaocai.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 联网搜索服务：知识库未命中时兜底检索公开网页。
 *
 * <p>支持两种数据源：
 * <ul>
 *   <li>{@code bocha} —— 博查 Web Search API（官方接口，需 BOCHA_API_KEY，注册送免费额度）</li>
 *   <li>{@code bing} —— 抓取 cn.bing.com 搜索结果页（零成本、无需密钥）</li>
 * </ul>
 * provider 配为 {@code auto} 时：有博查密钥就走博查，否则自动退回 Bing 抓取；
 * 博查调用失败也会自动降级到 Bing，保证功能可用。
 *
 * <p>任何异常都不会向上抛出，只返回空列表，避免影响主问答链路。
 */
@Component
public class WebSearchService {

	private static final Logger log = LoggerFactory.getLogger(WebSearchService.class);

	/** 浏览器 UA，避免被搜索页判定为爬虫 */
	private static final String USER_AGENT =
			"Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

	/** Bing 单条结果块 */
	private static final Pattern BING_BLOCK = Pattern.compile("<li class=\"b_algo\"", Pattern.DOTALL);
	/** Bing 标题与链接 */
	private static final Pattern BING_TITLE = Pattern.compile(
			"<h2[^>]*>\\s*<a[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", Pattern.DOTALL);
	/** Bing 站点名 */
	private static final Pattern BING_SITE = Pattern.compile(
			"<div class=\"tptt\">(.*?)</div>", Pattern.DOTALL);
	/** Bing 摘要段落 */
	private static final Pattern BING_PARAGRAPH = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.DOTALL);

	private final ObjectMapper objectMapper = new ObjectMapper();

	/** 数据源：auto / bing / bocha */
	@Value("${app.web-search.provider:auto}")
	private String provider;

	/** 博查 API Key，缺省读环境变量 BOCHA_API_KEY */
	@Value("${app.web-search.bocha-key:}")
	private String bochaKey;

	/** 单次搜索超时秒数 */
	@Value("${app.web-search.timeout-seconds:12}")
	private int timeoutSeconds;

	/**
	 * 联网搜索停用词：学生口语化提问里的礼貌语、疑问词、动作词，
	 * 直接全局剔除，避免搜索引擎把它们当成关键词（例如把「介绍」搜成词典释义）。
	 * 长的词必须排在前面，否则会被短词先吃掉。
	 */
	private static final Pattern SEARCH_STOPWORDS = Pattern.compile(
			"请问一下|请问|请帮我|帮我|麻烦你|麻烦|我想知道|我想问一下|我想问|我想了解|我想|"
					+ "想知道|想了解|了解一下|了解下|介绍一下|介绍下|介绍|讲讲|讲一下|说说|说一下|"
					+ "告诉我|查询一下|查询|查一下|查查|搜一下|搜索一下|搜索|"
					+ "什么是|啥是|是什么|是谁|是哪|在哪儿|在哪|怎么样|怎么|怎样|如何|为什么|为啥|为何|"
					+ "有没有|能否|可以吗|可以|一下|一些|请|呢|吗|吧|啊|呀|么|嘛");

	/** 标点与空白 */
	private static final Pattern SEPARATOR = Pattern.compile(
			"[\\s\\p{Punct}，。？！、；：“”‘’（）《》【】…—－·]+");

	/**
	 * 联网搜索。
	 *
	 * @param query 查询词
	 * @param count 期望返回条数
	 * @return 搜索结果，失败时返回空列表
	 */
	public List<WebResult> search(String query, int count) {
		if (query == null || query.isBlank()) {
			return List.of();
		}
		String keyword = buildSearchQuery(query);
		int limit = Math.max(1, Math.min(count, 10));
		if (useBocha()) {
			List<WebResult> bocha = searchByBocha(keyword, limit);
			if (!bocha.isEmpty()) {
				return bocha;
			}
			log.warn("博查搜索无结果或调用失败，降级为 Bing 抓取");
		}
		return searchByBing(keyword, limit);
	}

	/**
	 * 把学生口语化问题清洗成适合搜索引擎的关键词。
	 *
	 * <p>例如「请介绍一下郑州财经学院」→「郑州财经学院」。
	 * 若不处理，搜索引擎会把「介绍」当成关键词，返回词典释义这类无关结果。
	 *
	 * @param question 原始问题
	 * @return 检索关键词
	 */
	public String buildSearchQuery(String question) {
		if (question == null || question.isBlank()) {
			return question == null ? "" : question;
		}
		String text = SEARCH_STOPWORDS.matcher(question).replaceAll(" ");
		text = SEPARATOR.matcher(text).replaceAll(" ").trim();
		if (text.length() < 2) {
			return question.trim();
		}
		return text.length() > 60 ? text.substring(0, 60) : text;
	}

	/**
	 * 当前是否使用博查数据源。
	 *
	 * @return true 表示使用博查
	 */
	private boolean useBocha() {
		String p = provider == null ? "auto" : provider.trim().toLowerCase();
		if ("bocha".equals(p)) {
			return true;
		}
		if ("bing".equals(p)) {
			return false;
		}
		return bochaKey != null && !bochaKey.isBlank();
	}

	/**
	 * 调用博查 Web Search API。
	 *
	 * @param query 查询词
	 * @param count 条数
	 * @return 结果列表
	 */
	private List<WebResult> searchByBocha(String query, int count) {
		List<WebResult> results = new ArrayList<>();
		if (bochaKey == null || bochaKey.isBlank()) {
			return results;
		}
		try {
			String body = objectMapper.writeValueAsString(java.util.Map.of(
					"query", query,
					"count", count,
					"summary", true,
					"freshness", "noLimit"));
			HttpRequest request = HttpRequest.newBuilder()
					.uri(URI.create("https://api.bochaai.com/v1/web-search"))
					.header("Content-Type", "application/json")
					.header("Authorization", "Bearer " + bochaKey.trim())
					.timeout(Duration.ofSeconds(timeoutSeconds))
					.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
					.build();
			HttpResponse<String> response = httpClient()
					.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if (response.statusCode() != 200) {
				log.warn("博查搜索返回非 200：{}", response.statusCode());
				return results;
			}
			JsonNode root = objectMapper.readTree(response.body());
			JsonNode values = root.path("data").path("webPages").path("value");
			if (!values.isArray()) {
				values = root.path("webPages").path("value");
			}
			for (JsonNode node : values) {
				if (results.size() >= count) {
					break;
				}
				String url = node.path("url").asText("");
				String title = node.path("name").asText("");
				if (url.isBlank() || title.isBlank()) {
					continue;
				}
				String site = node.path("siteName").asText("");
				String snippet = node.path("summary").asText("");
				if (snippet.isBlank()) {
					snippet = node.path("snippet").asText("");
				}
				results.add(new WebResult(title, url, site.isBlank() ? hostOf(url) : site, snippet));
			}
		} catch (Exception e) {
			log.warn("博查搜索异常：{}", e.getMessage());
		}
		return results;
	}

	/**
	 * 抓取 cn.bing.com 搜索结果页。
	 *
	 * @param query 查询词
	 * @param count 条数
	 * @return 结果列表
	 */
	private List<WebResult> searchByBing(String query, int count) {
		List<WebResult> results = new ArrayList<>();
		try {
			String url = "https://cn.bing.com/search?q="
					+ URLEncoder.encode(query, StandardCharsets.UTF_8)
					+ "&setlang=zh-Hans&ensearch=0";
			HttpRequest request = HttpRequest.newBuilder()
					.uri(URI.create(url))
					.header("User-Agent", USER_AGENT)
					.header("Accept-Language", "zh-CN,zh;q=0.9")
					.header("Accept", "text/html,application/xhtml+xml")
					.timeout(Duration.ofSeconds(timeoutSeconds))
					.GET()
					.build();
			HttpResponse<String> response = httpClient()
					.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if (response.statusCode() != 200) {
				log.warn("Bing 抓取返回非 200：{}", response.statusCode());
				return results;
			}
			results = parseBingHtml(response.body(), count);
		} catch (Exception e) {
			log.warn("Bing 抓取异常：{}", e.getMessage());
		}
		return results;
	}

	/**
	 * 解析 Bing 搜索结果页 HTML。
	 *
	 * @param html 页面内容
	 * @param count 条数
	 * @return 结果列表
	 */
	List<WebResult> parseBingHtml(String html, int count) {
		List<WebResult> results = new ArrayList<>();
		if (html == null || html.isBlank()) {
			return results;
		}
		String[] blocks = BING_BLOCK.split(html);
		for (int i = 1; i < blocks.length && results.size() < count; i++) {
			String block = blocks[i];
			Matcher titleMatcher = BING_TITLE.matcher(block);
			if (!titleMatcher.find()) {
				continue;
			}
			String url = titleMatcher.group(1).trim();
			String title = stripTags(titleMatcher.group(2));
			if (url.isBlank() || title.isBlank() || !url.startsWith("http")) {
				continue;
			}
			String site = "";
			Matcher siteMatcher = BING_SITE.matcher(block);
			if (siteMatcher.find()) {
				site = stripTags(siteMatcher.group(1));
			}
			String snippet = "";
			Matcher paraMatcher = BING_PARAGRAPH.matcher(block);
			while (paraMatcher.find()) {
				String text = stripTags(paraMatcher.group(1));
				if (text.length() > 40) {
					snippet = text;
					break;
				}
			}
			results.add(new WebResult(title, url, site.isBlank() ? hostOf(url) : site, snippet));
		}
		return results;
	}

	/**
	 * 创建 HTTP 客户端。
	 *
	 * <p>不设置任何代理：Java 默认的 ProxySelector 只认 -Dhttp.proxyHost 等
	 * 系统属性，不读 http_proxy 环境变量，所以直连即可。
	 * 注意不要给应用 JVM 传 -Dhttps.proxyHost，否则本地代理会拦截 TLS 导致证书校验失败。
	 *
	 * @return 客户端
	 */
	private HttpClient httpClient() {
		return HttpClient.newBuilder()
				.version(HttpClient.Version.HTTP_1_1)
				.followRedirects(HttpClient.Redirect.NORMAL)
				.connectTimeout(Duration.ofSeconds(Math.max(3, timeoutSeconds / 2)))
				.build();
	}

	/**
	 * 去除 HTML 标签与实体，压缩空白。
	 *
	 * @param html 原始片段
	 * @return 纯文本
	 */
	private String stripTags(String html) {
		if (html == null) {
			return "";
		}
		String text = html.replaceAll("<[^>]+>", "");
		text = text.replace("&nbsp;", " ")
				.replace("&amp;", "&")
				.replace("&lt;", "<")
				.replace("&gt;", ">")
				.replace("&quot;", "\"")
				.replace("&#39;", "'");
		text = text.replaceAll("&#(\\d+);", " ");
		return text.replaceAll("\\s+", " ").trim();
	}

	/**
	 * 取 URL 的域名部分。
	 *
	 * @param url 链接
	 * @return 域名
	 */
	private String hostOf(String url) {
		try {
			String host = URI.create(url).getHost();
			return host == null ? "网页" : host;
		} catch (Exception e) {
			return "网页";
		}
	}

	/**
	 * 联网搜索结果。
	 */
	public static class WebResult {

		/** 网页标题 */
		private final String title;

		/** 网页地址 */
		private final String url;

		/** 站点名 */
		private final String site;

		/** 摘要 */
		private final String snippet;

		public WebResult(String title, String url, String site, String snippet) {
			this.title = title;
			this.url = url;
			this.site = site;
			this.snippet = snippet;
		}

		public String getTitle() {
			return title;
		}

		public String getUrl() {
			return url;
		}

		public String getSite() {
			return site;
		}

		public String getSnippet() {
			return snippet;
		}
	}
}
