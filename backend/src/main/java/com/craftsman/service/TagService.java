package com.craftsman.service;

import com.craftsman.entity.ProductTag;
import com.craftsman.repository.ProductTagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 标签管理服务
 */
@Service
@RequiredArgsConstructor
public class TagService {

    private final ProductTagRepository tagRepository;

    /**
     * 获取所有启用的标签
     */
    public List<TagDTO> getAllTags() {
        List<ProductTag> tags = tagRepository.findByStatusOrderBySortOrderAsc(1);
        return tags.stream().map(this::toDTO).toList();
    }

    /**
     * 分页获取标签
     */
    public Page<TagDTO> getTagsPage(String keyword, Integer status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ProductTag> tags = tagRepository.findByKeywordAndStatus(keyword, status, pageable);
        return tags.map(this::toDTO);
    }

    /**
     * 创建标签
     */
    @Transactional
    public TagDTO createTag(TagRequest request) {
        // 检查名称是否重复
        if (tagRepository.findByName(request.getName()).isPresent()) {
            throw new RuntimeException("标签名称已存在");
        }

        ProductTag tag = ProductTag.builder()
                .name(request.getName().trim())
                .useCount(0)
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .status(request.getStatus() != null ? request.getStatus() : 1)
                .build();

        ProductTag saved = tagRepository.save(tag);
        return toDTO(saved);
    }

    /**
     * 更新标签
     */
    @Transactional
    public TagDTO updateTag(Long id, TagRequest request) {
        ProductTag tag = tagRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("标签不存在"));

        // 检查名称是否与其他标签重复
        tagRepository.findByName(request.getName()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new RuntimeException("标签名称已存在");
            }
        });

        tag.setName(request.getName().trim());
        if (request.getSortOrder() != null) {
            tag.setSortOrder(request.getSortOrder());
        }
        if (request.getStatus() != null) {
            tag.setStatus(request.getStatus());
        }

        ProductTag saved = tagRepository.save(tag);
        return toDTO(saved);
    }

    /**
     * 删除标签
     */
    @Transactional
    public void deleteTag(Long id) {
        ProductTag tag = tagRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("标签不存在"));
        tagRepository.delete(tag);
    }

    /**
     * 合并标签(将sourceIds合并到targetId)
     */
    @Transactional
    public TagDTO mergeTags(Long targetId, List<Long> sourceIds) {
        ProductTag targetTag = tagRepository.findById(targetId)
                .orElseThrow(() -> new RuntimeException("目标标签不存在"));

        int totalUseCount = targetTag.getUseCount();
        for (Long sourceId : sourceIds) {
            ProductTag sourceTag = tagRepository.findById(sourceId)
                    .orElseThrow(() -> new RuntimeException("源标签不存在: " + sourceId));
            totalUseCount += sourceTag.getUseCount();
            tagRepository.delete(sourceTag);
        }

        targetTag.setUseCount(totalUseCount);
        ProductTag saved = tagRepository.save(targetTag);
        return toDTO(saved);
    }

    /**
     * 更新标签状态
     */
    @Transactional
    public void updateStatus(Long id, Integer status) {
        ProductTag tag = tagRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("标签不存在"));
        tag.setStatus(status);
        tagRepository.save(tag);
    }

    private TagDTO toDTO(ProductTag tag) {
        return TagDTO.builder()
                .id(tag.getId())
                .name(tag.getName())
                .useCount(tag.getUseCount())
                .sortOrder(tag.getSortOrder())
                .status(tag.getStatus())
                .createdAt(tag.getCreatedAt() != null 
                        ? tag.getCreatedAt().toString() 
                        : null)
                .build();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class TagDTO {
        private Long id;
        private String name;
        private Integer useCount;
        private Integer sortOrder;
        private Integer status;
        private String createdAt;
    }

    @lombok.Data
    public static class TagRequest {
        private String name;
        private Integer sortOrder;
        private Integer status;
    }
}
