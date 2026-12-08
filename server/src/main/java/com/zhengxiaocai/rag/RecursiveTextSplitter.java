package com.zhengxiaocai.rag;

import com.zhengxiaocai.common.BizException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 递归字符切分器，分隔策略对齐 Python RecursiveCharacterTextSplitter。
 */
@Component
public class RecursiveTextSplitter {

	/** 切分分隔符，优先段落、换行、中文句读 */
	private static final List<String> SEPARATORS = Arrays.asList("\n\n", "\n", "。", "；", " ", "");

	/**
	 * 按块大小与重叠切分文本。
	 *
	 * @param text 原文
	 * @param chunkSize 块大小
	 * @param chunkOverlap 重叠长度
	 * @return 分片列表
	 */
	public List<String> splitText(String text, int chunkSize, int chunkOverlap) {
		if (text == null || text.isBlank()) {
			throw new BizException("文档切分结果为空");
		}
		List<String> pieces = splitRecursive(text, 0, chunkSize);
		List<String> chunks = merge(pieces, chunkSize, chunkOverlap);
		List<String> result = new ArrayList<>();
		for (String chunk : chunks) {
			String t = chunk == null ? "" : chunk.trim();
			if (!t.isEmpty()) {
				result.add(t);
			}
		}
		if (result.isEmpty()) {
			throw new BizException("文档切分结果为空");
		}
		return result;
	}

	/**
	 * 按分隔符递归切开超长文本。
	 *
	 * @param text 文本
	 * @param sepIndex 当前分隔符下标
	 * @param chunkSize 块大小
	 * @return 片段
	 */
	private List<String> splitRecursive(String text, int sepIndex, int chunkSize) {
		List<String> result = new ArrayList<>();
		if (text.length() <= chunkSize || sepIndex >= SEPARATORS.size()) {
			if (!text.isEmpty()) {
				if (text.length() <= chunkSize) {
					result.add(text);
				} else {
					for (int i = 0; i < text.length(); i += chunkSize) {
						result.add(text.substring(i, Math.min(text.length(), i + chunkSize)));
					}
				}
			}
			return result;
		}
		String sep = SEPARATORS.get(sepIndex);
		List<String> parts;
		if (sep.isEmpty()) {
			parts = new ArrayList<>();
			for (int i = 0; i < text.length(); i += chunkSize) {
				parts.add(text.substring(i, Math.min(text.length(), i + chunkSize)));
			}
			return parts;
		}
		parts = Arrays.asList(text.split(java.util.regex.Pattern.quote(sep), -1));
		for (int i = 0; i < parts.size(); i++) {
			String part = parts.get(i);
			if (i < parts.size() - 1) {
				part = part + sep;
			}
			if (part.length() > chunkSize) {
				result.addAll(splitRecursive(part, sepIndex + 1, chunkSize));
			} else if (!part.isEmpty()) {
				result.add(part);
			}
		}
		return result;
	}

	/**
	 * 合并小片段并保留重叠。
	 *
	 * @param pieces 片段
	 * @param chunkSize 块大小
	 * @param overlap 重叠
	 * @return 分片
	 */
	private List<String> merge(List<String> pieces, int chunkSize, int overlap) {
		List<String> chunks = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		for (String piece : pieces) {
			if (current.length() + piece.length() <= chunkSize) {
				current.append(piece);
			} else {
				if (current.length() > 0) {
					chunks.add(current.toString());
					String prev = current.toString();
					String keep = prev.substring(Math.max(0, prev.length() - overlap));
					current = new StringBuilder(keep);
				}
				if (piece.length() > chunkSize) {
					if (current.length() > 0) {
						chunks.add(current.toString());
						current = new StringBuilder();
					}
					chunks.addAll(splitRecursive(piece, SEPARATORS.size() - 1, chunkSize));
				} else {
					current.append(piece);
				}
			}
		}
		if (current.length() > 0) {
			chunks.add(current.toString());
		}
		return chunks;
	}
}
