package com.aiwork.helper.ai.tools;

import com.aiwork.helper.ai.knowledge.PDFProcessor;
import com.aiwork.helper.ai.knowledge.VectorStoreService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;

/**
 * 知识库 Tool 集合。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeTools {

    /**
     * RAG 检索默认召回数量。
     */
    private static final int QUERY_TOP_K = 5;

    /**
     * 向量距离阈值，COSINE 距离越小表示越相似。
     */
    private static final double MAX_VECTOR_DISTANCE = 0.65D;

    /**
     * PDF 滑动窗口分块大小。
     */
    private static final int CHUNK_SIZE = 700;

    /**
     * PDF 滑动窗口重叠长度。
     */
    private static final int CHUNK_OVERLAP = 100;

    /**
     * Redis + RediSearch 向量检索服务。
     */
    private final VectorStoreService vectorStoreService;

    /**
     * PDF 解析与滑动窗口分块服务。
     */
    private final PDFProcessor pdfProcessor;

    /**
     * 从知识库检索相关内容。
     */
    @Tool(description = "从知识库查询答案。当用户询问公司制度、规章、员工手册、请假政策、考勤制度、审批流程等知识相关问题时使用。")
    public String queryKnowledge(
            @ToolParam(description = "用户的问题") String question
    ) {
        log.info("Tool 调用 - queryKnowledge: question={}", question);
        try {
            List<VectorStoreService.StoredDocument> similarDocs =
                    vectorStoreService.searchSimilar(question, QUERY_TOP_K, MAX_VECTOR_DISTANCE);
            if (similarDocs.isEmpty()) {
                return "知识库中没有找到相似度足够高的内容，请先上传 PDF 文档或换一种问法。";
            }
            StringBuilder context = new StringBuilder();
            context.append("以下是知识库检索结果，请基于这些内容回答，并保留来源信息。\n\n");
            for (int i = 0; i < similarDocs.size(); i++) {
                VectorStoreService.StoredDocument doc = similarDocs.get(i);
                context.append(String.format(
                        "【来源%d】文件: %s，分块: %d，向量距离: %.4f\n%s\n\n",
                        i + 1,
                        doc.getSource(),
                        doc.getChunkIndex(),
                        doc.getScore(),
                        doc.getContent()));
            }
            return context.toString();
        } catch (Exception e) {
            log.error("知识库查询失败", e);
            return "知识库查询失败: " + e.getMessage();
        }
    }

    /**
     * 使用 PDF 文件更新知识库。
     */
    @Tool(description = "更新知识库。当用户要求根据上传的 PDF 文件更新知识库时使用。如果用户没有提供路径，请先调用 getLatestUploadedFilePath 获取文件路径。")
    public String updateKnowledge(
            @ToolParam(description = "PDF 文件路径，如果用户没有提供具体路径，可以为空", required = false) String filePath
    ) {
        log.info("Tool 调用 - updateKnowledge: filePath={}", filePath);
        try {
            String resolvedPath = resolvePdfPath(filePath);
            if (resolvedPath == null || resolvedPath.isBlank()) {
                return "请先上传 PDF 文件，或提供 PDF 文件路径。";
            }
            if (!new File(resolvedPath).exists()) {
                return "文件不存在: " + resolvedPath;
            }
            List<PDFProcessor.DocumentChunk> chunks =
                    pdfProcessor.loadAndSplitPDF(resolvedPath, CHUNK_SIZE, CHUNK_OVERLAP);
            vectorStoreService.addDocuments(chunks);
            return String.format(
                    "知识库更新成功\n文件: %s\n文档分块数: %d\n当前知识库大小: %d",
                    resolvedPath,
                    chunks.size(),
                    vectorStoreService.size());
        } catch (Exception e) {
            log.error("知识库更新失败", e);
            return "知识库更新失败: " + e.getMessage();
        }
    }

    /**
     * 清空知识库。
     */
    @Tool(description = "清空知识库。当用户要求清空或重置知识库时使用。")
    public String clearKnowledge() {
        log.info("Tool 调用 - clearKnowledge");
        try {
            int sizeBefore = vectorStoreService.size();
            vectorStoreService.clear();
            return String.format(
                    "知识库已清空\n清空前文档数: %d\n当前知识库大小: %d",
                    sizeBefore,
                    vectorStoreService.size());
        } catch (Exception e) {
            log.error("清空知识库失败", e);
            return "清空知识库失败: " + e.getMessage();
        }
    }

    /**
     * 解析 PDF 路径，支持用户不传路径时自动取最近上传文件。
     */
    private String resolvePdfPath(String filePath) {
        String resolvedPath = filePath;
        if (resolvedPath == null || resolvedPath.isBlank()) {
            resolvedPath = resolveLatestUploadedPath();
        }
        if (resolvedPath == null || resolvedPath.isBlank()) {
            return null;
        }
        File file = new File(resolvedPath);
        if (file.isAbsolute()) {
            return file.getAbsolutePath();
        }
        return new File(System.getProperty("user.dir"), resolvedPath).getAbsolutePath();
    }

    /**
     * 获取当前用户最近上传的文件路径。
     */
    private String resolveLatestUploadedPath() {
        String userId = TodoTools.getCurrentUserId();
        if (userId == null || userId.isBlank()) {
            return null;
        }
        var files = FileTools.getUploadedFiles(userId);
        if (files.isEmpty()) {
            return null;
        }
        return files.get(files.size() - 1).getFilePath();
    }
}
