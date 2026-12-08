package com.zhengxiaocai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 文档分片表 t_doc_chunk。
 */
@TableName("t_doc_chunk")
public class DocChunk {

	/** 主键 */
	@TableId(type = IdType.AUTO)
	private Integer id;

	/** 所属文档编号 */
	private Integer documentId;

	/** 分片序号 */
	private Integer chunkIndex;

	/** 分片文本 */
	private String content;

	/** 字符数 */
	private Integer charCount;

	/** 向量编号 */
	private String vectorId;

	/** 创建时间 */
	private LocalDateTime createTime;

	public Integer getId() {
		return id;
	}

	public void setId(Integer id) {
		this.id = id;
	}

	public Integer getDocumentId() {
		return documentId;
	}

	public void setDocumentId(Integer documentId) {
		this.documentId = documentId;
	}

	public Integer getChunkIndex() {
		return chunkIndex;
	}

	public void setChunkIndex(Integer chunkIndex) {
		this.chunkIndex = chunkIndex;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public Integer getCharCount() {
		return charCount;
	}

	public void setCharCount(Integer charCount) {
		this.charCount = charCount;
	}

	public String getVectorId() {
		return vectorId;
	}

	public void setVectorId(String vectorId) {
		this.vectorId = vectorId;
	}

	public LocalDateTime getCreateTime() {
		return createTime;
	}

	public void setCreateTime(LocalDateTime createTime) {
		this.createTime = createTime;
	}
}
