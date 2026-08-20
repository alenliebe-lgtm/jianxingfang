package com.craftsman.service;

import com.craftsman.entity.UserBlock;
import com.craftsman.repository.UserBlockRepository;
import com.craftsman.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户拉黑服务
 * 拉黑是单向关系：A 拉黑 B 后，A 的社区 Feed 不再显示 B 的内容。
 */
@Service
@RequiredArgsConstructor
public class BlockService {

    private final UserBlockRepository userBlockRepository;
    private final UserRepository userRepository;

    /**
     * 拉黑用户
     *
     * @return true 新建拉黑，false 已是重复拉黑
     */
    @Transactional
    public boolean blockUser(Long blockerId, Long blockedId) {
        if (blockerId == null || blockedId == null) {
            throw new RuntimeException("参数错误");
        }
        if (blockerId.equals(blockedId)) {
            throw new RuntimeException("不能拉黑自己");
        }
        if (!userRepository.existsById(blockedId)) {
            throw new RuntimeException("被拉黑的用户不存在");
        }
        if (userBlockRepository.existsByBlockerIdAndBlockedId(blockerId, blockedId)) {
            return false;
        }
        userBlockRepository.save(UserBlock.builder().blockerId(blockerId).blockedId(blockedId).build());
        return true;
    }

    /**
     * 取消拉黑
     */
    @Transactional
    public void unblockUser(Long blockerId, Long blockedId) {
        if (blockerId == null || blockedId == null) {
            throw new RuntimeException("参数错误");
        }
        userBlockRepository.deleteByBlockerIdAndBlockedId(blockerId, blockedId);
    }

    /**
     * 当前用户拉黑的所有用户 ID
     */
    public List<Long> getBlockedIds(Long blockerId) {
        if (blockerId == null) {
            return List.of();
        }
        return userBlockRepository.findBlockedIdByBlockerId(blockerId);
    }
}