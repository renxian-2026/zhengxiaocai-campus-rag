package com.zhengxiaocai.ai.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 图注服务：把文档中的图片或页面渲染图交给多模态大模型（VLM），生成文字描述。
 *
 * <p>用于弥补 TikaDocumentReader 只抽取文字、导致文档内图片与图表全部丢失的问题。
 * 描述文本会与正文合并后再分块向量化。</p>
 *
 * <p><b>注意</b>：本工程对话 base-url 指向 DeepSeek，DeepSeek 不提供 VLM；
 * 若 {@code vlm-model} 调用失败（HTTP 400/404），图注返回空，不影响 Tika 文本向量化主链路。</p>
 */
@Service
public class ImageDescribeService {

    private static final Logger log = LoggerFactory.getLogger(ImageDescribeService.class);

    private static final String CAPTION_PROMPT = """
            请用简体中文客观描述这张图片的内容，用于知识库检索。
            要求：
            1. 如果是图表，说明图表类型、横纵轴含义、关键数据与趋势；
            2. 如果是表格，按行列还原其中的文字与数值；
            3. 如果是流程图或架构图，说明各个节点及其连接关系；
            4. 如果是普通图片或截图，说明画面主体与其中的关键文字。
            只输出描述正文，不要添加"这张图片展示了"之类的开场语。
            """;

    private final ChatClient chatClient;

    @Value("${oa.ai.image-caption.vlm-model:qwen-vl-max}")
    private String vlmModel;

    @Value("${oa.ai.image-caption.render-dpi:120}")
    private float renderDpi;

    @Value("${oa.ai.image-caption.max-images:20}")
    private int maxImages;

    public ImageDescribeService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    /**
     * 提取文档中的图片并逐张生成文字描述。
     *
     * @param file 文档文件
     * @param ext  小写扩展名（pdf / docx）
     * @return 每张图片的文字描述；无图片或全部失败时返回空列表
     */
    public List<String> describe(File file, String ext) {
        List<byte[]> images;
        try {
            images = switch (ext) {
                case "pdf" -> renderPdf(file);
                case "docx" -> extractDocxImages(file);
                default -> List.of();
            };
        } catch (Exception e) {
            log.warn("提取文档图片失败，跳过图注：{}", e.getMessage());
            return List.of();
        }
        if (images.isEmpty()) {
            return List.of();
        }
        List<String> captions = new ArrayList<>();
        int limit = Math.min(images.size(), maxImages);
        for (int i = 0; i < limit; i++) {
            String caption = caption(images.get(i));
            if (caption != null && !caption.isBlank()) {
                captions.add("【第 " + (i + 1) + " 张】" + caption.strip());
            }
        }
        log.info("图注完成：共 {} 张，成功 {} 张", limit, captions.size());
        return captions;
    }

    private String caption(byte[] imageBytes) {
        try {
            MimeType mimeType = detectMimeType(imageBytes);
            return chatClient.prompt()
                    .options(OpenAiChatOptions.builder().model(vlmModel))
                    .user(spec -> spec.text(CAPTION_PROMPT)
                            .media(mimeType, new ByteArrayResource(imageBytes)))
                    .call()
                    .content();
        } catch (Exception e) {
            log.warn("VLM 图注调用失败：{}", e.getMessage());
            return null;
        }
    }

    private List<byte[]> renderPdf(File file) throws IOException {
        List<byte[]> result = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(file)) {
            PDFRenderer renderer = new PDFRenderer(document);
            int pages = Math.min(document.getNumberOfPages(), maxImages);
            for (int i = 0; i < pages; i++) {
                BufferedImage image = renderer.renderImageWithDPI(i, renderDpi, ImageType.RGB);
                result.add(toPng(image));
            }
        }
        return result;
    }

    private List<byte[]> extractDocxImages(File file) throws IOException {
        List<byte[]> result = new ArrayList<>();
        try (XWPFDocument document = new XWPFDocument(new FileInputStream(file))) {
            for (XWPFPictureData picture : document.getAllPictures()) {
                result.add(picture.getData());
            }
        }
        return result;
    }

    private byte[] toPng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private MimeType detectMimeType(byte[] bytes) {
        if (bytes.length > 8
                && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return MimeTypeUtils.IMAGE_PNG;
        }
        if (bytes.length > 3
                && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            return MimeTypeUtils.IMAGE_JPEG;
        }
        return MimeTypeUtils.IMAGE_PNG;
    }
}
