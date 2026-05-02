package com.aiwork.helper.repository;

import com.aiwork.helper.entity.AgentStep;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Agent Tool 调用步骤数据访问接口。
 */
@Repository
public interface AgentStepRepository extends MongoRepository<AgentStep, String> {

    /**
     * 查询某次 Agent 执行下的全部 Tool 调用步骤。
     */
    List<AgentStep> findByRunIdOrderByStartAtAsc(String runId);
}
