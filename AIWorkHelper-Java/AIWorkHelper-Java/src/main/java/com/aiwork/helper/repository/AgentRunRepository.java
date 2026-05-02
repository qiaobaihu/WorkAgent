package com.aiwork.helper.repository;

import com.aiwork.helper.entity.AgentRun;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Agent 执行记录数据访问接口。
 */
@Repository
public interface AgentRunRepository extends MongoRepository<AgentRun, String> {

    /**
     * 按用户倒序查询最近的 Agent 执行记录。
     */
    List<AgentRun> findByUserIdOrderByStartAtDesc(String userId);
}
