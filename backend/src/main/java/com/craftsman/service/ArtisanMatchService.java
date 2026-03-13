package com.craftsman.service;

import com.craftsman.entity.Product;
import com.craftsman.entity.User;
import com.craftsman.repository.ProductRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 本地智能匹配匠人服务
 * 基于关键字匹配、商品销量和权重打分机制
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArtisanMatchService {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class MatchResult {
        private List<ArtisanMatchDTO> matches;
        private String summary;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ArtisanMatchDTO {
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
     * 根据需求描述匹配匠人
     */
    public MatchResult matchArtisans(String requirement) {
        if (requirement == null || requirement.trim().isEmpty()) {
            return MatchResult.builder()
                    .matches(Collections.emptyList())
                    .summary("请输入您的需求描述")
                    .build();
        }

        // 1. 获取所有状态正常的匠人
        List<User> artisans = userRepository.findAll().stream()
                .filter(u -> u.getRole() == User.ROLE_ARTISAN && u.getStatus() == User.STATUS_ENABLED)
                .toList();

        if (artisans.isEmpty()) {
            return MatchResult.builder()
                    .matches(Collections.emptyList())
                    .summary("暂无可匹配的匠人")
                    .build();
        }

        // 2. 获取所有在售商品
        List<Product> allProducts = productRepository.findAll().stream()
                .filter(p -> p.getStatus() == Product.STATUS_ON && p.getIsDeleted() == 0)
                .toList();

        Map<Long, List<Product>> artisanProductMap = allProducts.stream()
                .collect(Collectors.groupingBy(Product::getArtisanId));

        // 清理一下请求中的标点符号作为简单的切词或直接在目标文字中包含检查
        String reqRaw = requirement.toLowerCase();

        // 提取连续的2字或以上词语片段进行简单分词，为简化我们直接查找子串或者包含字符集
        List<ArtisanMatchDTO> matches = artisans.stream()
                .map(artisan -> {
                    List<Product> products = artisanProductMap.getOrDefault(artisan.getId(), Collections.emptyList());
                    int totalSales = products.stream()
                            .mapToInt(p -> p.getSalesCount() != null ? p.getSalesCount() : 0).sum();

                    int scoreScore = 0;
                    int keywordHitCount = 0;

                    // 1. 技能库匹配权重：+30 每命中
                    String skills = artisan.getSkills() != null ? artisan.getSkills().toLowerCase() : "";
                    if (!skills.isEmpty() && isContains(skills, reqRaw)) {
                        scoreScore += 30;
                        keywordHitCount++;
                    }

                    // 2. 简介匹配权重：+20 每命中
                    String bio = artisan.getBio() != null ? artisan.getBio().toLowerCase() : "";
                    if (!bio.isEmpty() && isContains(bio, reqRaw)) {
                        scoreScore += 20;
                        keywordHitCount++;
                    }

                    // 3. 商品标题匹配权重：商品标题命中 +15 每件
                    long productHits = products.stream()
                            .filter(p -> p.getName() != null && isContains(p.getName().toLowerCase(), reqRaw))
                            .count();

                    if (productHits > 0) {
                        scoreScore += productHits * 15;
                        keywordHitCount += productHits;
                    }

                    // 4. 基础数据加分
                    scoreScore += products.size() * 2; // 商品数
                    scoreScore += totalSales; // 销量

                    // 基础分 50，避免过低，最高限制 99
                    int finalScore = Math.min(50 + scoreScore, 99);

                    // 构建解释文本
                    String matchReason;
                    if (keywordHitCount > 0) {
                        matchReason = String.format("与您的需求具有强相关性，该匠人拥有 %d 款商品，总销量 %d 件", products.size(), totalSales);
                    } else if (products.size() > 0) {
                        // 次选推荐：没有直接关键字但也有商品
                        finalScore = Math.min(60 + (totalSales / 2), 85);
                        matchReason = String.format("综合资质优秀，拥有 %d 款在售商品，累计销量 %d 件", products.size(), totalSales);
                    } else {
                        // 垫底推荐项
                        finalScore = 55;
                        matchReason = "该平台入驻匠人，期待您的发掘";
                    }

                    return ArtisanMatchDTO.builder()
                            .artisanId(artisan.getId())
                            .artisanName(artisan.getNickname() != null ? artisan.getNickname() : artisan.getUsername())
                            .avatar(artisan.getAvatar())
                            .productCount(products.size())
                            .totalSales(totalSales)
                            .reason(matchReason)
                            .matchScore(finalScore)
                            .productNames(products.stream().map(Product::getName).limit(3).toList())
                            .build();
                })
                .filter(dto -> dto.getMatchScore() >= 60) // 过滤掉太低的分数
                .sorted(Comparator.comparingInt(ArtisanMatchDTO::getMatchScore).reversed()) // 按分数倒序
                .limit(3) // 只取前三
                .toList();

        String summaryText = matches.isEmpty()
                ? "抱歉，根据您的描述，我们暂时未找到非常匹配的匠人，建议更换关键词重试。"
                : "我们根据您的输入要求检索了全站的匠人信息和擅长领域，为您寻找到匹配度最高的 " + matches.size() + " 位师傅。";

        return MatchResult.builder()
                .matches(matches)
                .summary(summaryText)
                .build();
    }

    // 简单的包含判定处理，以字为粒度进行部分子串检查。若要专业全文搜索请引入ElasticSearch。
    private boolean isContains(String target, String requirement) {
        // 如果用户的需求中包含目标字符串的内容（例如用户输入"想要一个陶瓷杯"，目标内容"陶瓷"）
        // 或者 目标内容中包含用户的部分输入。简单的包含逻辑：
        if (target.contains(requirement) || requirement.contains(target)) {
            return true;
        }
        // 切割需求里的主要名词(简单模拟)去目标里找
        for (String token : requirement.split("[,，。!?、\\s]+")) {
            if (token.length() >= 2 && target.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
