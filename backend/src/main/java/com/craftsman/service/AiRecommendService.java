package com.craftsman.service;

import com.craftsman.entity.Product;
import com.craftsman.entity.User;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 智能推荐匠人服务
 * 使用 Spring AI 调用大语言模型，根据消费者需求智能推荐最佳匠人
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiRecommendService {

    private final ChatClient.Builder chatClientBuilder;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    /**
     * 推荐结果 DTO
     */
    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class RecommendResult {
        private List<ArtisanRecommendation> recommendations;
        private String summary;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ArtisanRecommendation {
        private Long artisanId;
        private String artisanName;
        private String avatar;
        private int productCount;
        private int totalSales;
        private String reason;
        private int matchScore;
        private List<String> productNames;
    }

    /**
     * 根据需求描述智能推荐匠人
     *
     * @param requirementDescription 消费者的需求描述
     * @return 推荐结果
     */
    public RecommendResult recommend(String requirementDescription) {
        // 1. 收集所有匠人数据
        List<User> artisans = userRepository.findAll().stream()
                .filter(u -> u.getRole() == User.ROLE_ARTISAN && u.getStatus() == User.STATUS_ENABLED)
                .toList();

        if (artisans.isEmpty()) {
            return RecommendResult.builder()
                    .recommendations(Collections.emptyList())
                    .summary("暂无可推荐的匠人")
                    .build();
        }

        // 2. 收集每个匠人的商品数据
        List<Product> allProducts = productRepository.findAll().stream()
                .filter(p -> p.getStatus() == Product.STATUS_ON && p.getIsDeleted() == 0)
                .toList();

        // 3. 构建匠人信息摘要
        StringBuilder artisanInfo = new StringBuilder();
        Map<Long, List<Product>> artisanProductMap = allProducts.stream()
                .collect(Collectors.groupingBy(Product::getArtisanId));

        for (User artisan : artisans) {
            List<Product> products = artisanProductMap.getOrDefault(artisan.getId(), Collections.emptyList());
            int totalSales = products.stream().mapToInt(p -> p.getSalesCount() != null ? p.getSalesCount() : 0).sum();
            String productNames = products.stream().map(Product::getName).collect(Collectors.joining("、"));

            artisanInfo.append(String.format(
                    "匠人ID: %d | 名字: %s | 商品数量: %d | 总销量: %d | 商品列表: [%s]\n",
                    artisan.getId(),
                    artisan.getNickname() != null ? artisan.getNickname() : artisan.getUsername(),
                    products.size(),
                    totalSales,
                    productNames.isEmpty() ? "暂无商品" : productNames));
        }

        // 4. 构建 Prompt
        String prompt = String.format("""
                你是匠心坊手工艺品平台的AI推荐助手。请根据消费者的需求，从以下匠人中推荐最匹配的1-3位匠人。

                【消费者需求】
                %s

                【平台匠人信息】
                %s

                请严格按照以下JSON格式返回推荐结果（不要返回其他内容）：
                {
                  "recommendations": [
                    {
                      "artisanId": 匠人ID数字,
                      "reason": "推荐理由（50字以内）",
                      "matchScore": 匹配度分数(1-100)
                    }
                  ],
                  "summary": "整体推荐总结（80字以内）"
                }

                注意：
                1. 只推荐与需求最相关的匠人，不要推荐不匹配的
                2. matchScore 要根据匹配程度合理打分
                3. reason 要具体说明为什么推荐该匠人
                4. 必须返回纯JSON，不要包含markdown标记
                """, requirementDescription, artisanInfo.toString());

        // 5. 调用 AI
        try {
            ChatClient chatClient = chatClientBuilder.build();
            String aiResponse = chatClient.prompt()
                    .user(prompt)
                    .call()
                    .content();

            log.info("AI 推荐原始响应: {}", aiResponse);

            // 6. 解析响应
            return parseAiResponse(aiResponse, artisans, artisanProductMap);

        } catch (Exception e) {
            log.error("AI 推荐调用失败，回退到规则匹配", e);
            // 回退：使用简单规则匹配
            return fallbackRecommend(requirementDescription, artisans, artisanProductMap);
        }
    }

    /**
     * 解析 AI 返回的 JSON 响应
     */
    private RecommendResult parseAiResponse(String aiResponse, List<User> artisans,
            Map<Long, List<Product>> artisanProductMap) {
        try {
            // 清理可能的 markdown 标记
            String json = aiResponse.trim();
            if (json.startsWith("```")) {
                json = json.replaceAll("```json\\s*", "").replaceAll("```\\s*$", "").trim();
            }

            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var tree = mapper.readTree(json);

            List<ArtisanRecommendation> recommendations = new ArrayList<>();
            var recsNode = tree.get("recommendations");
            if (recsNode != null && recsNode.isArray()) {
                for (var node : recsNode) {
                    long artisanId = node.get("artisanId").asLong();
                    String reason = node.has("reason") ? node.get("reason").asText() : "AI 推荐";
                    int matchScore = node.has("matchScore") ? node.get("matchScore").asInt() : 80;

                    // 查找匠人详情
                    artisans.stream()
                            .filter(a -> a.getId().equals(artisanId))
                            .findFirst()
                            .ifPresent(artisan -> {
                                List<Product> products = artisanProductMap.getOrDefault(artisanId,
                                        Collections.emptyList());
                                int totalSales = products.stream()
                                        .mapToInt(p -> p.getSalesCount() != null ? p.getSalesCount() : 0).sum();

                                recommendations.add(ArtisanRecommendation.builder()
                                        .artisanId(artisanId)
                                        .artisanName(artisan.getNickname() != null ? artisan.getNickname()
                                                : artisan.getUsername())
                                        .avatar(artisan.getAvatar())
                                        .productCount(products.size())
                                        .totalSales(totalSales)
                                        .reason(reason)
                                        .matchScore(matchScore)
                                        .productNames(products.stream().map(Product::getName).limit(3).toList())
                                        .build());
                            });
                }
            }

            String summary = tree.has("summary") ? tree.get("summary").asText() : "已为您推荐最匹配的匠人";

            return RecommendResult.builder()
                    .recommendations(recommendations)
                    .summary(summary)
                    .build();

        } catch (Exception e) {
            log.error("解析 AI 响应失败: {}", aiResponse, e);
            return RecommendResult.builder()
                    .recommendations(Collections.emptyList())
                    .summary("AI 推荐解析失败，请稍后重试")
                    .build();
        }
    }

    /**
     * 回退推荐：基于简单规则匹配（当 AI 不可用时）
     */
    private RecommendResult fallbackRecommend(String requirement, List<User> artisans,
            Map<Long, List<Product>> artisanProductMap) {
        // 按商品数量和销量排序
        List<ArtisanRecommendation> recommendations = artisans.stream()
                .map(artisan -> {
                    List<Product> products = artisanProductMap.getOrDefault(artisan.getId(), Collections.emptyList());
                    int totalSales = products.stream()
                            .mapToInt(p -> p.getSalesCount() != null ? p.getSalesCount() : 0).sum();

                    // 简单关键词匹配
                    long matchCount = products.stream()
                            .filter(p -> {
                                String name = p.getName().toLowerCase();
                                String req = requirement.toLowerCase();
                                return req.chars().mapToObj(c -> String.valueOf((char) c))
                                        .anyMatch(name::contains);
                            }).count();

                    int score = (int) (matchCount * 20 + products.size() * 5 + totalSales);
                    score = Math.min(score, 100);

                    return ArtisanRecommendation.builder()
                            .artisanId(artisan.getId())
                            .artisanName(artisan.getNickname() != null ? artisan.getNickname() : artisan.getUsername())
                            .avatar(artisan.getAvatar())
                            .productCount(products.size())
                            .totalSales(totalSales)
                            .reason("该匠人拥有 " + products.size() + " 款商品，总销量 " + totalSales + " 件")
                            .matchScore(Math.max(score, 60))
                            .productNames(products.stream().map(Product::getName).limit(3).toList())
                            .build();
                })
                .sorted(Comparator.comparingInt(ArtisanRecommendation::getMatchScore).reversed())
                .limit(3)
                .toList();

        return RecommendResult.builder()
                .recommendations(recommendations)
                .summary("已根据匠人商品和销量为您推荐")
                .build();
    }
}
