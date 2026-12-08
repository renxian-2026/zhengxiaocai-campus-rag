package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.CategoryDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.DocChunk;
import com.zhengxiaocai.entity.KbCategory;
import com.zhengxiaocai.entity.KbDocument;
import com.zhengxiaocai.mapper.DocChunkMapper;
import com.zhengxiaocai.mapper.KbCategoryMapper;
import com.zhengxiaocai.mapper.KbDocumentMapper;
import com.zhengxiaocai.rag.DocumentLoader;
import com.zhengxiaocai.rag.RecursiveTextSplitter;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.service.ConfigService;
import com.zhengxiaocai.service.LogService;
import com.zhengxiaocai.util.FileUploadUtil;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库分类、文件上传、向量化与分片查看。
 *
 * <p>向量化存储层已由本地 JSON（{@code CampusVectorStore}）改为 Spring AI 官方
 * {@link VectorStore}（Redis 向量库），与 {@code RagChain.retrieve} 检索源一致。</p>
 */
@RestController
@RequestMapping("/api/v1/kb")
public class KnowledgeController {

	private final AuthHelper authHelper;
	private final KbCategoryMapper categoryMapper;
	private final KbDocumentMapper documentMapper;
	private final DocChunkMapper chunkMapper;
	private final LogService logService;
	private final FileUploadUtil fileUploadUtil;
	private final DocumentLoader documentLoader;
	private final RecursiveTextSplitter textSplitter;
	private final VectorStore vectorStore;
	private final ConfigService configService;

	/**
	 * 构造知识库控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param categoryMapper 分类 Mapper
	 * @param documentMapper 文档 Mapper
	 * @param chunkMapper 分片 Mapper
	 * @param logService 日志服务
	 * @param fileUploadUtil 上传工具
	 * @param documentLoader 文档解析
	 * @param textSplitter 切分器
	 * @param vectorStore 向量库（Redis 向量库 bean）
	 * @param configService 参数服务
	 */
	public KnowledgeController(AuthHelper authHelper, KbCategoryMapper categoryMapper, KbDocumentMapper documentMapper,
			DocChunkMapper chunkMapper, LogService logService, FileUploadUtil fileUploadUtil,
			DocumentLoader documentLoader, RecursiveTextSplitter textSplitter, VectorStore vectorStore,
			ConfigService configService) {
		this.authHelper = authHelper;
		this.categoryMapper = categoryMapper;
		this.documentMapper = documentMapper;
		this.chunkMapper = chunkMapper;
		this.logService = logService;
		this.fileUploadUtil = fileUploadUtil;
		this.documentLoader = documentLoader;
		this.textSplitter = textSplitter;
		this.vectorStore = vectorStore;
		this.configService = configService;
	}

	/**
	 * 查询全部知识库分类。
	 *
	 * @param request 请求
	 * @return 分类列表
	 */
	@GetMapping("/categories")
	public Result listCategories(HttpServletRequest request) {
		authHelper.requireAdmin(request);
		List<KbCategory> rows = categoryMapper.selectList(new LambdaQueryWrapper<KbCategory>()
				.orderByAsc(KbCategory::getSortNum).orderByAsc(KbCategory::getId));
		List<Map<String, Object>> data = new ArrayList<>();
		for (KbCategory row : rows) {
			data.add(VoConverter.categoryToMap(row));
		}
		return Result.ok(data);
	}

	/**
	 * 下拉选项，登录后学生端 FAQ 也可使用。
	 *
	 * @return 选项
	 */
	@GetMapping("/categories/options")
	public Result categoryOptions() {
		List<KbCategory> rows = categoryMapper.selectList(new LambdaQueryWrapper<KbCategory>().orderByAsc(KbCategory::getSortNum));
		List<Map<String, Object>> data = new ArrayList<>();
		for (KbCategory row : rows) {
			Map<String, Object> item = new HashMap<>();
			item.put("id", row.getId());
			item.put("name", row.getName());
			data.add(item);
		}
		return Result.ok(data);
	}

	/**
	 * 新增知识库分类。
	 *
	 * @param body 分类
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/categories")
	public Result createCategory(@RequestBody CategoryDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		KbCategory row = new KbCategory();
		row.setName(body.getName());
		row.setRemark(body.getRemark() == null ? "" : body.getRemark());
		row.setSortNum(body.getSortNum() == null ? 0 : body.getSortNum());
		categoryMapper.insert(row);
		logService.writeLog(admin.getUsername(), "admin", "知识库分类", "新增分类 " + body.getName(), request);
		return Result.ok(null, "新增成功");
	}

	/**
	 * 编辑知识库分类。
	 *
	 * @param cid 分类编号
	 * @param body 分类
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/categories/{cid}")
	public Result updateCategory(@PathVariable Integer cid, @RequestBody CategoryDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		KbCategory row = categoryMapper.selectById(cid);
		if (row == null) {
			throw new BizException("分类不存在");
		}
		row.setName(body.getName());
		row.setRemark(body.getRemark() == null ? "" : body.getRemark());
		row.setSortNum(body.getSortNum() == null ? 0 : body.getSortNum());
		categoryMapper.updateById(row);
		logService.writeLog(admin.getUsername(), "admin", "知识库分类", "编辑分类 " + body.getName(), request);
		return Result.ok(null, "保存成功");
	}

	/**
	 * 删除知识库分类。
	 *
	 * @param cid 分类编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@DeleteMapping("/categories/{cid}")
	public Result deleteCategory(@PathVariable Integer cid, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Long used = documentMapper.selectCount(new LambdaQueryWrapper<KbDocument>().eq(KbDocument::getCategoryId, cid));
		if (used != null && used > 0) {
			throw new BizException("该分类下仍有知识库文件，无法删除");
		}
		KbCategory row = categoryMapper.selectById(cid);
		if (row == null) {
			throw new BizException("分类不存在");
		}
		categoryMapper.deleteById(cid);
		logService.writeLog(admin.getUsername(), "admin", "知识库分类", "删除分类 " + row.getName(), request);
		return Result.ok(null, "删除成功");
	}

	/**
	 * 分页查询知识库文件。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param keyword 关键字
	 * @param categoryId 分类
	 * @param vectorStatus 向量状态
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping("/documents")
	public Result listDocuments(@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword,
			@RequestParam(value = "category_id", defaultValue = "0") int categoryId,
			@RequestParam(value = "vector_status", defaultValue = "") String vectorStatus,
			HttpServletRequest request) {
		authHelper.requireAdmin(request);
		LambdaQueryWrapper<KbDocument> q = new LambdaQueryWrapper<>();
		if (keyword != null && !keyword.isBlank()) {
			q.like(KbDocument::getFileName, keyword);
		}
		if (categoryId > 0) {
			q.eq(KbDocument::getCategoryId, categoryId);
		}
		if (vectorStatus != null && !vectorStatus.isBlank()) {
			q.eq(KbDocument::getVectorStatus, vectorStatus);
		}
		q.orderByDesc(KbDocument::getId);
		Page<KbDocument> p = documentMapper.selectPage(new Page<>(page, size), q);
		Map<Integer, String> catMap = new HashMap<>();
		for (KbCategory c : categoryMapper.selectList(null)) {
			catMap.put(c.getId(), c.getName());
		}
		List<Map<String, Object>> data = new ArrayList<>();
		for (KbDocument r : p.getRecords()) {
			data.add(VoConverter.documentToMap(r, catMap.getOrDefault(r.getCategoryId(), "")));
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 上传知识库文件，支持 txt/doc/docx/pdf/md。
	 *
	 * @param categoryId 分类编号
	 * @param file 文件
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/documents")
	public Result uploadDocument(@RequestParam("category_id") Integer categoryId,
			@RequestParam("file") MultipartFile file, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		String filename = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
		int dot = filename.lastIndexOf('.');
		String ext = dot >= 0 ? filename.substring(dot + 1).toLowerCase() : "";
		if ("markdown".equals(ext)) {
			ext = "md";
		}
		if ("docx".equals(ext)) {
			ext = "doc";
		}
		if (!List.of("txt", "doc", "pdf", "md").contains(ext)) {
			throw new BizException("仅支持 txt、doc、pdf、markdown 四种格式");
		}
		String path = fileUploadUtil.saveUpload(file, "kb");
		Path full = fileUploadUtil.absUploadPath(path);
		int size = 0;
		try {
			if (Files.exists(full)) {
				size = (int) Files.size(full);
			}
		} catch (Exception ignored) {
		}
		KbDocument row = new KbDocument();
		row.setCategoryId(categoryId);
		row.setFileName(filename);
		row.setFileType(ext);
		row.setFileSize(size);
		row.setFilePath(path);
		row.setVectorStatus("pending");
		row.setChunkCount(0);
		row.setAdminId(admin.getId());
		documentMapper.insert(row);
		logService.writeLog(admin.getUsername(), "admin", "知识库文件", "上传文件 " + filename, request);
		return Result.ok(VoConverter.documentToMap(row, ""), "上传成功");
	}

	/**
	 * 解析、切分并向量化指定知识库文件（写入 Redis 向量库）。
	 *
	 * @param docId 文档编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/documents/{docId}/vectorize")
	public Result vectorizeDocument(@PathVariable Integer docId, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		KbDocument row = documentMapper.selectById(docId);
		if (row == null) {
			throw new BizException("文件不存在");
		}
		Map<String, String> cfg = configService.getConfigMap();
		int chunkSize = configService.getInt(cfg, "chunk_size", 500);
		int chunkOverlap = configService.getInt(cfg, "chunk_overlap", 80);
		Path full = fileUploadUtil.absUploadPath(row.getFilePath());
		try {
			String text = documentLoader.load(full.toString());
			List<String> chunks = textSplitter.splitText(text, chunkSize, chunkOverlap);
			// 先删旧向量与分片，再重新写入，保证幂等
			List<DocChunk> oldChunks = chunkMapper.selectList(new LambdaQueryWrapper<DocChunk>()
					.eq(DocChunk::getDocumentId, row.getId()));
			List<String> oldIds = new ArrayList<>();
			for (DocChunk c : oldChunks) {
				if (c.getVectorId() != null && !c.getVectorId().isBlank()) {
					oldIds.add(c.getVectorId());
				}
			}
			if (!oldIds.isEmpty()) {
				vectorStore.delete(oldIds);
			}
			chunkMapper.delete(new LambdaQueryWrapper<DocChunk>().eq(DocChunk::getDocumentId, row.getId()));
			List<Document> docs = new ArrayList<>();
			for (int i = 0; i < chunks.size(); i++) {
				// id 格式 kb-{docId}-{index}，与 RagChain.parseChunkIndex 对齐
				String id = "kb-" + row.getId() + "-" + i;
				String content = chunks.get(i);
				Map<String, Object> meta = new HashMap<>();
				meta.put("docId", String.valueOf(row.getId()));
				meta.put("docName", row.getFileName());
				meta.put("fileType", row.getFileType());
				docs.add(new Document(id, content, meta));
				DocChunk chunk = new DocChunk();
				chunk.setDocumentId(row.getId());
				chunk.setChunkIndex(i);
				chunk.setContent(content);
				chunk.setCharCount(content.length());
				chunk.setVectorId(id);
				chunkMapper.insert(chunk);
			}
			// 百炼 embedding 接口限制单次 input ≤ 10 条，分批写入避免 400
			int batchSize = 10;
			for (int i = 0; i < docs.size(); i += batchSize) {
				vectorStore.add(new ArrayList<>(docs.subList(i, Math.min(i + batchSize, docs.size()))));
			}
			row.setVectorStatus("done");
			row.setChunkCount(chunks.size());
			documentMapper.updateById(row);
			logService.writeLog(admin.getUsername(), "admin", "知识库文件",
					"向量化 " + row.getFileName() + " 共" + chunks.size() + "片", request);
			Map<String, Object> data = new HashMap<>();
			data.put("chunkCount", chunks.size());
			return Result.ok(data, "向量化完成");
		} catch (BizException e) {
			row.setVectorStatus("fail");
			documentMapper.updateById(row);
			throw e;
		} catch (Exception e) {
			row.setVectorStatus("fail");
			documentMapper.updateById(row);
			throw new BizException("向量化失败：" + e.getMessage());
		}
	}

	/**
	 * 查看文档分片列表。
	 *
	 * @param docId 文档编号
	 * @param page 页码
	 * @param size 每页条数
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping("/documents/{docId}/chunks")
	public Result listChunks(@PathVariable Integer docId, @RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int size, HttpServletRequest request) {
		authHelper.requireAdmin(request);
		LambdaQueryWrapper<DocChunk> q = new LambdaQueryWrapper<DocChunk>().eq(DocChunk::getDocumentId, docId)
				.orderByAsc(DocChunk::getChunkIndex);
		Page<DocChunk> p = chunkMapper.selectPage(new Page<>(page, size), q);
		List<Map<String, Object>> data = new ArrayList<>();
		for (DocChunk r : p.getRecords()) {
			data.add(VoConverter.chunkToMap(r));
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 删除知识库文件及其向量与分片。
	 *
	 * @param docId 文档编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@DeleteMapping("/documents/{docId}")
	public Result deleteDocument(@PathVariable Integer docId, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		KbDocument row = documentMapper.selectById(docId);
		if (row == null) {
			throw new BizException("文件不存在");
		}
		List<DocChunk> oldChunks = chunkMapper.selectList(new LambdaQueryWrapper<DocChunk>()
				.eq(DocChunk::getDocumentId, row.getId()));
		List<String> oldIds = new ArrayList<>();
		for (DocChunk c : oldChunks) {
			if (c.getVectorId() != null && !c.getVectorId().isBlank()) {
				oldIds.add(c.getVectorId());
			}
		}
		if (!oldIds.isEmpty()) {
			vectorStore.delete(oldIds);
		}
		chunkMapper.delete(new LambdaQueryWrapper<DocChunk>().eq(DocChunk::getDocumentId, row.getId()));
		Path full = fileUploadUtil.absUploadPath(row.getFilePath());
		try {
			Files.deleteIfExists(full);
		} catch (Exception ignored) {
		}
		documentMapper.deleteById(row.getId());
		logService.writeLog(admin.getUsername(), "admin", "知识库文件", "删除文件 " + row.getFileName(), request);
		return Result.ok(null, "删除成功");
	}
}
