package com.zhengxiaocai.rag;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhengxiaocai.config.AppProperties;
import com.zhengxiaocai.entity.DocChunk;
import com.zhengxiaocai.entity.KbDocument;
import com.zhengxiaocai.mapper.DocChunkMapper;
import com.zhengxiaocai.mapper.KbDocumentMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 校园知识库向量存储：内存 SimpleVectorStore + JSON 文件持久化。
 */
// 向量存储已改用 Redis 向量库（见 com.zhengxiaocai.ai.config.RedisVectorStoreConfig）。
// 本类保留作回退参考，不再注册为 Spring Bean，启动时不再加载本地 JSON。
// @Component
// @Order(10)
public class CampusVectorStore implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(CampusVectorStore.class);

	private final SimpleVectorStore vectorStore;
	private final AppProperties appProperties;
	private final DocChunkMapper docChunkMapper;
	private final KbDocumentMapper kbDocumentMapper;
	private final Object lock = new Object();

	/**
	 * 构造向量库封装。
	 *
	 * @param embeddingModel 嵌入模型
	 * @param appProperties 应用配置
	 * @param docChunkMapper 分片 Mapper
	 * @param kbDocumentMapper 文档 Mapper
	 */
	public CampusVectorStore(EmbeddingModel embeddingModel, AppProperties appProperties,
			DocChunkMapper docChunkMapper, KbDocumentMapper kbDocumentMapper) {
		this.vectorStore = SimpleVectorStore.builder(embeddingModel).build();
		this.appProperties = appProperties;
		this.docChunkMapper = docChunkMapper;
		this.kbDocumentMapper = kbDocumentMapper;
	}

	/**
	 * 启动时加载 JSON；若不存在且数据库已有分片，则重新嵌入后保存。
	 *
	 * @param args 启动参数
	 */
	@Override
	public void run(ApplicationArguments args) {
		File file = vectorFile();
		try {
			if (file.exists() && file.length() > 0) {
				vectorStore.load(file);
				log.info("已从 JSON 加载向量库：{}", file.getAbsolutePath());
				return;
			}
			List<DocChunk> chunks = docChunkMapper.selectList(null);
			if (chunks == null || chunks.isEmpty()) {
				log.info("向量库为空，等待知识库向量化");
				return;
			}
			List<Document> docs = new ArrayList<>();
			for (DocChunk chunk : chunks) {
				KbDocument document = kbDocumentMapper.selectById(chunk.getDocumentId());
				docs.add(toDocument(chunk, document));
			}
			if (!docs.isEmpty()) {
				vectorStore.add(docs);
				persist();
				log.info("已根据数据库分片重建向量库，共 {} 片", docs.size());
			}
		} catch (Exception e) {
			log.error("初始化向量库失败：{}", e.getMessage(), e);
		}
	}

	/**
	 * 写入一批分片向量并持久化。
	 *
	 * @param documents Spring AI 文档
	 */
	public void addDocuments(List<Document> documents) {
		if (documents == null || documents.isEmpty()) {
			return;
		}
		synchronized (lock) {
			vectorStore.add(documents);
			persist();
		}
	}

	/**
	 * 按知识库文件编号删除全部向量。
	 *
	 * @param documentId 文档主键
	 */
	public void deleteByDocument(Integer documentId) {
		List<DocChunk> chunks = docChunkMapper.selectList(new LambdaQueryWrapper<DocChunk>()
				.eq(DocChunk::getDocumentId, documentId));
		List<String> ids = new ArrayList<>();
		for (DocChunk chunk : chunks) {
			if (chunk.getVectorId() != null && !chunk.getVectorId().isBlank()) {
				ids.add(chunk.getVectorId());
			}
		}
		if (ids.isEmpty()) {
			return;
		}
		synchronized (lock) {
			vectorStore.delete(ids);
			persist();
		}
	}

	/**
	 * 按向量检索相似分片。
	 *
	 * @param question 查询文本
	 * @param topK 返回条数
	 * @param scoreThreshold 相似度阈值
	 * @return 命中列表
	 */
	public List<Map<String, Object>> search(String question, int topK, double scoreThreshold) {
		if (topK <= 0) {
			return new ArrayList<>();
		}
		SearchRequest request = SearchRequest.builder()
				.query(question)
				.topK(Math.max(topK, 1))
				.similarityThreshold(scoreThreshold)
				.build();
		List<Document> hits = vectorStore.similaritySearch(request);
		List<Map<String, Object>> items = new ArrayList<>();
		if (hits == null) {
			return items;
		}
		for (Document hit : hits) {
			double score = hit.getScore() == null ? 0D : hit.getScore();
			if (score < scoreThreshold) {
				continue;
			}
			Map<String, Object> item = new HashMap<>();
			item.put("id", hit.getId());
			item.put("document", hit.getText() == null ? "" : hit.getText());
			item.put("metadata", hit.getMetadata() == null ? new HashMap<>() : hit.getMetadata());
			item.put("score", Math.round(score * 10000D) / 10000D);
			items.add(item);
		}
		return items;
	}

	/**
	 * 把数据库分片转为向量文档。
	 *
	 * @param chunk 分片
	 * @param document 所属文件
	 * @return Document
	 */
	public Document toDocument(DocChunk chunk, KbDocument document) {
		Map<String, Object> meta = new HashMap<>();
		meta.put("document_id", chunk.getDocumentId() == null ? 0 : chunk.getDocumentId());
		meta.put("file_name", document == null || document.getFileName() == null ? "" : document.getFileName());
		meta.put("category_id", document == null || document.getCategoryId() == null ? 0 : document.getCategoryId());
		meta.put("chunk_index", chunk.getChunkIndex() == null ? 0 : chunk.getChunkIndex());
		String id = chunk.getVectorId() == null || chunk.getVectorId().isBlank()
				? ("doc" + chunk.getDocumentId() + "_c" + chunk.getChunkIndex())
				: chunk.getVectorId();
		return Document.builder()
				.id(id)
				.text(chunk.getContent() == null ? "" : chunk.getContent())
				.metadata(meta)
				.build();
	}

	/**
	 * 构造分片 Document。
	 *
	 * @param vectorId 向量编号
	 * @param content 文本
	 * @param documentId 文档编号
	 * @param fileName 文件名
	 * @param categoryId 分类编号
	 * @param chunkIndex 分片序号
	 * @return Document
	 */
	public Document buildDocument(String vectorId, String content, Integer documentId, String fileName,
			Integer categoryId, int chunkIndex) {
		Map<String, Object> meta = new HashMap<>();
		meta.put("document_id", documentId == null ? 0 : documentId);
		meta.put("file_name", fileName == null ? "" : fileName);
		meta.put("category_id", categoryId == null ? 0 : categoryId);
		meta.put("chunk_index", chunkIndex);
		return Document.builder().id(vectorId).text(content).metadata(meta).build();
	}

	/**
	 * 持久化到 JSON 文件。
	 */
	private void persist() {
		try {
			File file = vectorFile();
			Path parent = file.toPath().getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			vectorStore.save(file);
		} catch (Exception e) {
			log.error("保存向量库 JSON 失败：{}", e.getMessage(), e);
		}
	}

	/**
	 * 向量 JSON 文件。
	 *
	 * @return 文件
	 */
	private File vectorFile() {
		return Paths.get(appProperties.getVectorFile()).toFile();
	}
}
