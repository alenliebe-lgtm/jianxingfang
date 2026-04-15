package com.craftsman.service;

import com.craftsman.entity.AdContent;
import com.craftsman.entity.AdPosition;
import com.craftsman.repository.AdContentRepository;
import com.craftsman.repository.AdPositionRepository;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 广告位服务层
 */
@Service
@RequiredArgsConstructor
public class AdService {

    private final AdPositionRepository adPositionRepository;
    private final AdContentRepository adContentRepository;

    // ============ DTO定义 ============

    @Data
    @Builder
    public static class AdPositionDTO {
        private Long id;
        private String positionCode;
        private String positionName;
        private String description;
        private Integer status;
        private Integer sortOrder;
        private Long adCount;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    public static class AdContentDTO {
        private Long id;
        private Long positionId;
        private String positionName;
        private String title;
        private String imageUrl;
        private String linkUrl;
        private String linkType;
        private Long linkTarget;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Integer status;
        private Integer sortOrder;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    @Builder
    public static class AdPositionRequest {
        private Long id;
        private String positionCode;
        private String positionName;
        private String description;
        private Integer status;
        private Integer sortOrder;
    }

    @Data
    @Builder
    public static class AdContentRequest {
        private Long id;
        private Long positionId;
        private String title;
        private String imageUrl;
        private String linkUrl;
        private String linkType;
        private Long linkTarget;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Integer status;
        private Integer sortOrder;
    }

    // ============ 公开接口(前端展示) ============

    /**
     * 根据位置编码获取广告内容(前端展示)
     */
    public List<AdContentDTO> getAdContentsByCode(String positionCode) {
        AdPosition position = adPositionRepository
                .findByPositionCodeAndIsDeleted(positionCode, 0)
                .orElse(null);

        if (position == null || position.getStatus() != AdPosition.STATUS_ENABLED) {
            return List.of();
        }

        List<AdContent> contents = adContentRepository.findValidContentsByPositionId(
                position.getId(), LocalDateTime.now());

        return contents.stream()
                .map(this::toAdContentDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取所有启用的广告位
     */
    public List<AdPositionDTO> getEnabledPositions() {
        List<AdPosition> positions = adPositionRepository
                .findByStatusAndIsDeletedOrderBySortOrderDesc(AdPosition.STATUS_ENABLED, 0);

        return positions.stream()
                .map(this::toAdPositionDTO)
                .collect(Collectors.toList());
    }

    // ============ 管理接口 ============

    /**
     * 分页获取广告位列表
     */
    public Page<AdPositionDTO> getPositionsPage(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<AdPosition> positionPage = adPositionRepository.searchPositions(keyword, pageable);

        // 获取每个广告位的广告数量
        Map<Long, Long> countMap = positionPage.getContent().stream()
                .collect(Collectors.toMap(
                        AdPosition::getId,
                        p -> adContentRepository.countByPositionIdAndIsDeleted(p.getId(), 0)
                ));

        return positionPage.map(p -> {
            AdPositionDTO dto = toAdPositionDTO(p);
            dto.setAdCount(countMap.getOrDefault(p.getId(), 0L));
            return dto;
        });
    }

    /**
     * 获取广告位详情
     */
    public AdPositionDTO getPositionById(Long id) {
        return adPositionRepository.findById(id)
                .filter(p -> p.getIsDeleted() == 0)
                .map(p -> {
                    AdPositionDTO dto = toAdPositionDTO(p);
                    dto.setAdCount(adContentRepository.countByPositionIdAndIsDeleted(p.getId(), 0));
                    return dto;
                })
                .orElse(null);
    }

    /**
     * 创建/更新广告位
     */
    @Transactional
    public AdPositionDTO savePosition(AdPositionRequest request) {
        // 校验位置编码唯一性
        if (adPositionRepository.existsByPositionCodeExcludingId(
                request.getPositionCode(), request.getId())) {
            throw new RuntimeException("位置编码已存在: " + request.getPositionCode());
        }

        AdPosition position;
        if (request.getId() != null) {
            position = adPositionRepository.findById(request.getId())
                    .orElseThrow(() -> new RuntimeException("广告位不存在"));
        } else {
            position = AdPosition.builder().build();
        }

        position.setPositionCode(request.getPositionCode());
        position.setPositionName(request.getPositionName());
        position.setDescription(request.getDescription());
        position.setStatus(request.getStatus() != null ? request.getStatus() : AdPosition.STATUS_ENABLED);
        position.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);
        position.setIsDeleted(0);

        position = adPositionRepository.save(position);
        return toAdPositionDTO(position);
    }

    /**
     * 删除广告位(逻辑删除)
     */
    @Transactional
    public void deletePosition(Long id) {
        AdPosition position = adPositionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("广告位不存在"));

        position.setIsDeleted(1);
        adPositionRepository.save(position);

        // 同时逻辑删除该广告位下的所有广告内容
        List<AdContent> contents = adContentRepository
                .findByPositionIdAndIsDeletedOrderBySortOrderAsc(id, 0);
        contents.forEach(c -> c.setIsDeleted(1));
        adContentRepository.saveAll(contents);
    }

    /**
     * 更新广告位状态
     */
    @Transactional
    public void updatePositionStatus(Long id, Integer status) {
        AdPosition position = adPositionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("广告位不存在"));
        position.setStatus(status);
        adPositionRepository.save(position);
    }

    /**
     * 分页获取广告内容列表
     */
    public Page<AdContentDTO> getContentsPage(Long positionId, Integer status, String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<AdContent> contentPage = adContentRepository.searchContents(positionId, status, keyword, pageable);

        // 获取广告位名称映射
        Map<Long, String> positionNameMap = adPositionRepository.findAllById(
                contentPage.getContent().stream()
                        .map(AdContent::getPositionId)
                        .distinct()
                        .collect(Collectors.toList())
        ).stream().collect(Collectors.toMap(AdPosition::getId, AdPosition::getPositionName));

        return contentPage.map(c -> {
            AdContentDTO dto = toAdContentDTO(c);
            dto.setPositionName(positionNameMap.get(c.getPositionId()));
            return dto;
        });
    }

    /**
     * 获取广告位下的所有广告内容
     */
    public List<AdContentDTO> getContentsByPositionId(Long positionId) {
        List<AdContent> contents = adContentRepository
                .findByPositionIdAndIsDeletedOrderBySortOrderAsc(positionId, 0);

        return contents.stream()
                .map(this::toAdContentDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取广告内容详情
     */
    public AdContentDTO getContentById(Long id) {
        return adContentRepository.findById(id)
                .filter(c -> c.getIsDeleted() == 0)
                .map(this::toAdContentDTO)
                .orElse(null);
    }

    /**
     * 创建/更新广告内容
     */
    @Transactional
    public AdContentDTO saveContent(AdContentRequest request) {
        // 校验广告位是否存在
        AdPosition position = adPositionRepository.findById(request.getPositionId())
                .filter(p -> p.getIsDeleted() == 0)
                .orElseThrow(() -> new RuntimeException("广告位不存在"));

        AdContent content;
        if (request.getId() != null) {
            content = adContentRepository.findById(request.getId())
                    .orElseThrow(() -> new RuntimeException("广告内容不存在"));
        } else {
            content = AdContent.builder().build();
        }

        content.setPositionId(request.getPositionId());
        content.setTitle(request.getTitle());
        content.setImageUrl(request.getImageUrl());
        content.setLinkUrl(request.getLinkUrl());
        content.setLinkType(request.getLinkType());
        content.setLinkTarget(request.getLinkTarget());
        content.setStartTime(request.getStartTime());
        content.setEndTime(request.getEndTime());
        content.setStatus(request.getStatus() != null ? request.getStatus() : AdContent.STATUS_ENABLED);
        content.setSortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0);
        content.setIsDeleted(0);

        content = adContentRepository.save(content);
        return toAdContentDTO(content);
    }

    /**
     * 删除广告内容(逻辑删除)
     */
    @Transactional
    public void deleteContent(Long id) {
        AdContent content = adContentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("广告内容不存在"));

        content.setIsDeleted(1);
        adContentRepository.save(content);
    }

    /**
     * 更新广告内容状态
     */
    @Transactional
    public void updateContentStatus(Long id, Integer status) {
        AdContent content = adContentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("广告内容不存在"));
        content.setStatus(status);
        adContentRepository.save(content);
    }

    // ============ 私有方法 ============

    private AdPositionDTO toAdPositionDTO(AdPosition position) {
        return AdPositionDTO.builder()
                .id(position.getId())
                .positionCode(position.getPositionCode())
                .positionName(position.getPositionName())
                .description(position.getDescription())
                .status(position.getStatus())
                .sortOrder(position.getSortOrder())
                .createdAt(position.getCreatedAt())
                .updatedAt(position.getUpdatedAt())
                .build();
    }

    private AdContentDTO toAdContentDTO(AdContent content) {
        return AdContentDTO.builder()
                .id(content.getId())
                .positionId(content.getPositionId())
                .title(content.getTitle())
                .imageUrl(content.getImageUrl())
                .linkUrl(content.getLinkUrl())
                .linkType(content.getLinkType())
                .linkTarget(content.getLinkTarget())
                .startTime(content.getStartTime())
                .endTime(content.getEndTime())
                .status(content.getStatus())
                .sortOrder(content.getSortOrder())
                .createdAt(content.getCreatedAt())
                .updatedAt(content.getUpdatedAt())
                .build();
    }
}
