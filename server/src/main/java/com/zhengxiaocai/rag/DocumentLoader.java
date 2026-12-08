package com.zhengxiaocai.rag;

import com.zhengxiaocai.common.BizException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * 校园知识库文档加载器，支持 txt、markdown、pdf、docx。
 */
@Component
public class DocumentLoader {

	/**
	 * 按扩展名解析文件内容为纯文本。
	 *
	 * @param filePath 本地绝对路径
	 * @return 纯文本
	 */
	public String load(String filePath) {
		File file = new File(filePath);
		if (!file.exists()) {
			throw new BizException("文件不存在，无法解析");
		}
		String name = file.getName().toLowerCase();
		int dot = name.lastIndexOf('.');
		String ext = dot >= 0 ? name.substring(dot) : "";
		if (".txt".equals(ext)) {
			return loadTxt(file);
		}
		if (".md".equals(ext) || ".markdown".equals(ext)) {
			return loadMarkdown(file);
		}
		if (".pdf".equals(ext)) {
			return loadPdf(file);
		}
		if (".doc".equals(ext) || ".docx".equals(ext)) {
			return loadDoc(file);
		}
		throw new BizException("仅支持 txt、doc、pdf、markdown 四种知识库文件");
	}

	/**
	 * 读取纯文本，自动尝试常见编码。
	 *
	 * @param file 文件
	 * @return 文本
	 */
	private String loadTxt(File file) {
		Charset[] charsets = new Charset[] {StandardCharsets.UTF_8, Charset.forName("GBK"), Charset.forName("GB2312"), StandardCharsets.UTF_16};
		for (Charset charset : charsets) {
			try {
				return Files.readString(file.toPath(), charset);
			} catch (Exception ignored) {
			}
		}
		throw new BizException("文本文件编码无法识别");
	}

	/**
	 * 将 Markdown 转为纯文本。
	 *
	 * @param file 文件
	 * @return 文本
	 */
	private String loadMarkdown(File file) {
		String raw = loadTxt(file);
		String text = raw.replaceAll("(?s)```.*?```", " ");
		text = text.replaceAll("!\\[[^\\]]*\\]\\([^)]*\\)", " ");
		text = text.replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1");
		text = text.replaceAll("#{1,6}\\s*", "");
		text = text.replaceAll("[*_`>]+", " ");
		text = text.replaceAll("\\s+", " ");
		return text.trim();
	}

	/**
	 * 使用 PDFBox 提取 PDF 文本。
	 *
	 * @param file 文件
	 * @return 文本
	 */
	private String loadPdf(File file) {
		try (PDDocument document = Loader.loadPDF(file)) {
			PDFTextStripper stripper = new PDFTextStripper();
			String text = stripper.getText(document);
			if (text == null || text.isBlank()) {
				throw new BizException("PDF 未能提取到文本，请确认不是扫描件");
			}
			return text.trim();
		} catch (BizException e) {
			throw e;
		} catch (Exception e) {
			throw new BizException("PDF 解析失败：" + e.getMessage());
		}
	}

	/**
	 * 解析 Word 文档。旧版二进制 .doc 无法解析时给出明确提示。
	 *
	 * @param file 文件
	 * @return 文本
	 */
	private String loadDoc(File file) {
		try (FileInputStream in = new FileInputStream(file); XWPFDocument doc = new XWPFDocument(in)) {
			List<String> parts = new ArrayList<>();
			for (XWPFParagraph p : doc.getParagraphs()) {
				if (p.getText() != null && !p.getText().isBlank()) {
					parts.add(p.getText());
				}
			}
			for (XWPFTable table : doc.getTables()) {
				for (XWPFTableRow row : table.getRows()) {
					List<String> cells = new ArrayList<>();
					for (XWPFTableCell cell : row.getTableCells()) {
						if (cell.getText() != null && !cell.getText().isBlank()) {
							cells.add(cell.getText().trim());
						}
					}
					if (!cells.isEmpty()) {
						parts.add(String.join(" ", cells));
					}
				}
			}
			String text = String.join("\n", parts).trim();
			if (text.isEmpty()) {
				throw new BizException("Word 文档内容为空");
			}
			return text;
		} catch (BizException e) {
			throw e;
		} catch (Exception e) {
			throw new BizException("暂不支持旧版 .doc 二进制格式，请另存为 .docx 后重新上传");
		}
	}
}
