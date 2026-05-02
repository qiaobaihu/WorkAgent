/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.service.impl;

import com.aiwork.helper.dto.request.*;
import com.aiwork.helper.dto.response.DepartmentResponse;
import com.aiwork.helper.dto.response.DepartmentTreeResponse;
import com.aiwork.helper.dto.response.DepartmentUserResponse;
import com.aiwork.helper.entity.Department;
import com.aiwork.helper.entity.DepartmentUser;
import com.aiwork.helper.entity.User;
import com.aiwork.helper.exception.BusinessException;
import com.aiwork.helper.repository.DepartmentRepository;
import com.aiwork.helper.repository.DepartmentUserRepository;
import com.aiwork.helper.repository.UserRepository;
import com.aiwork.helper.service.DepartmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 部门服务实现
 * 对应Go版本: internal/logic/department.go
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DepartmentServiceImpl implements DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final DepartmentUserRepository departmentUserRepository;
    private final UserRepository userRepository;

    @Override
    public DepartmentTreeResponse soa() {
        // 获取所有部门
        List<Department> allDepartments = departmentRepository.findAll();

        // 收集所有负责人ID
        Set<String> leaderIds = allDepartments.stream()
                .map(Department::getLeaderId)
                .filter(id -> id != null && !id.isEmpty())
                .collect(Collectors.toSet());

        // 批量查询所有负责人信息
        // 初始化一个空的 HashMap，用于存储部门负责人 ID 到姓名的映射
        Map<String, String> leaderMap = new HashMap<>();
        // 如果收集到的负责人 ID 集合不为空，才需要查询数据库
        if (!leaderIds.isEmpty()) {
            // 调用 userRepository 的批量查询方法，根据 ID 列表一次性查出所有负责人实体
            List<User> leaders = userRepository.findByIdIn(new ArrayList<>(leaderIds));
            // 将查询到的负责人列表转换为 Map，key 为 User.id，value 为 User.name，方便后续根据 ID 快速获取姓名
            leaderMap = leaders.stream()
                    .collect(Collectors.toMap(User::getId, User::getName));
        }
        // 查询所有部门用户关联
        List<DepartmentUser> allDepUsers = departmentUserRepository.findAll();

        // 收集所有用户ID
        // 1. 将部门用户关联列表 allDepUsers 转成 Stream，准备逐条处理
        Set<String> allUserIds = allDepUsers.stream()
                // 2. 对每条 DepartmentUser 调用 getUserId()，提取出用户 ID，形成 Stream<String>
                // map 方法：把 Stream 中的每一个 DepartmentUser 元素“映射”成它的 userId（String）
                // 这里用方法引用 DepartmentUser::getUserId 等价于 lambda 表达式 du -> du.getUserId()
                // 执行完后，Stream 的元素类型由 DepartmentUser 变为 String
                .map(DepartmentUser::getUserId)
                // 3. 将流中所有用户 ID 收集到一个 Set 中，自动去重
                .collect(Collectors.toSet());

        // 批量查询所有用户信息
        Map<String, String> userMap = new HashMap<>();
        if (!allUserIds.isEmpty()) {
            List<User> users = userRepository.findByIdIn(new ArrayList<>(allUserIds));
            userMap = users.stream()
                    .collect(Collectors.toMap(User::getId, User::getName));
        }

        // 统计每个部门的用户数量和用户列表
        Map<String, Long> depUserCountMap = new HashMap<>();
        Map<String, List<DepartmentUserResponse>> depUsersMap = new HashMap<>();

        // 由于 Lambda 表达式或匿名内部类中只能引用“事实 final”的局部变量，
        // 而 userMap 在后面会被重新赋值，因此先把它变成“事实 final”的 finalUserMap，
        // 以便在 for 循环体内能够安全地读取。
        final Map<String, String> finalUserMap = userMap;

        // 遍历每一条“部门-用户”关联记录，完成两件事：
        // 1. 统计每个部门下到底有多少用户；
        // 2. 把用户基本信息（ID、姓名）封装成 DepartmentUserResponse，按部门分组存好。
        for (DepartmentUser depUser : allDepUsers) {

            // 用 merge 做“部门→人数”累加：如果 depId 第一次出现，初始值 1L；
            // 如果已经存在，就把旧值 +1（Long::sum）。
            depUserCountMap.merge(depUser.getDepId(), 1L, Long::sum);

            // 根据 userId 去刚才批量查出来的 finalUserMap 里拿用户名，
            // 如果 map 里没这个人（用户被删除或数据异常），就兜底成空串。
            String userName = finalUserMap.get(depUser.getUserId());

            // 用建造器模式把当前这条关联记录包装成前端需要的 VO 对象。
            DepartmentUserResponse userResp = DepartmentUserResponse.builder()
                    .id(depUser.getId())          // 关联表主键
                    .userId(depUser.getUserId())  // 用户 ID
                    .depId(depUser.getDepId())    // 部门 ID
                    .userName(userName != null ? userName : "") // 用户姓名（兜底空串）
                    .build();

            // computeIfAbsent：如果 depUsersMap 里还没有这个 depId 的 List，就新建一个 ArrayList；
            // 然后把刚才封装好的 userResp 加进去，实现“按部门聚合用户列表”。
            depUsersMap.computeIfAbsent(depUser.getDepId(), k -> new ArrayList<>()).add(userResp);
        }
        // 按父路径分组部门
        Map<String, List<DepartmentResponse>> groupDep = new HashMap<>();
        List<DepartmentResponse> rootDep = new ArrayList<>();

        final Map<String, String> finalLeaderMap = leaderMap;
        for (Department dep : allDepartments) {
            DepartmentResponse depResp = buildDepartmentResponse(dep);

            // 填充负责人名称
            if (finalLeaderMap.containsKey(dep.getLeaderId())) {
                depResp.setLeader(finalLeaderMap.get(dep.getLeaderId()));
            }

            // 填充部门成员数量
            depResp.setCount(depUserCountMap.getOrDefault(dep.getId(), 0L));

            // 填充部门用户列表
            depResp.setUsers(depUsersMap.getOrDefault(dep.getId(), new ArrayList<>()));

            if (dep.getParentPath() == null || dep.getParentPath().isEmpty()) {
                // 根部门
                rootDep.add(depResp);
            } else {
                // 子部门
                groupDep.computeIfAbsent(dep.getParentPath(), k -> new ArrayList<>()).add(depResp);
            }
        }

        // 构建部门树
        buildTree(rootDep, groupDep);

        return DepartmentTreeResponse.builder()
                .child(rootDep)
                .build();
    }

    @Override
    public DepartmentResponse info(String id) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new BusinessException("部门不存在"));

        User leader = userRepository.findById(department.getLeaderId())
                .orElseThrow(() -> new BusinessException("部门负责人不存在"));

        DepartmentResponse response = buildDepartmentResponse(department);
        response.setLeader(leader.getName());

        return response;
    }

    @Override
    public void create(DepartmentRequest request) {
        // 检查部门名称是否已存在
        Department existingDep = departmentRepository.findByName(request.getName());
        if (existingDep != null) {
            throw new BusinessException("已存在该部门");
        }

        // 构建父路径：如果传了父部门ID，就把父部门的完整层级路径拼出来，作为新部门的祖先路径
        // 1. 初始化父路径为空字符串，表示当前创建的部门没有上级
        String parentPath = "";
        
        // 2. 如果前端传入了父部门ID，并且该ID不是空字符串，则需要构建祖先路径
        if (request.getParentId() != null && !request.getParentId().isEmpty()) {
            // 2.1 先根据父部门ID去数据库查询，确保父部门真实存在；若不存在则抛业务异常
            Department parentDep = departmentRepository.findById(request.getParentId())
                    .orElseThrow(() -> new BusinessException("父部门不存在"));
            
            // 2.2 调用工具方法，把父部门已有的祖先路径与它自身的ID拼接，形成新的祖先路径
            //     拼接规则：在原有路径后追加 ":父部门ID"，保证层级用冒号分隔
            parentPath = buildParentPath(parentDep.getParentPath(), request.getParentId());
        }

        // 创建部门
        long currentTime = System.currentTimeMillis() / 1000;
        Department department = new Department();
        department.setName(request.getName());
        department.setParentId(request.getParentId());
        department.setParentPath(parentPath);
        department.setLevel(request.getLevel() != null ? request.getLevel() : 0);
        department.setLeaderId(request.getLeaderId());
        department.setCount(1L); // 创建时默认有1个成员（负责人）
        department.setCreateAt(currentTime);

        Department saved = departmentRepository.save(department);
        log.info("create department success, id: {}", saved.getId());

        // 将负责人添加到部门（会级联到所有父部门）
        addDepartmentUser(AddDepartmentUserRequest.builder()
                .depId(saved.getId())
                .userId(request.getLeaderId())
                .build());
    }

    @Override
    public void edit(DepartmentRequest request) {
        if (request.getId() == null || request.getId().isEmpty()) {
            throw new BusinessException("部门ID不能为空");
        }

        Department department = departmentRepository.findById(request.getId())
                .orElseThrow(() -> new BusinessException("部门不存在"));

        // 检查新名称是否重复
        Department existingDep = departmentRepository.findByName(request.getName());
        if (existingDep != null && !existingDep.getId().equals(request.getId())) {
            throw new BusinessException("已存在该部门");
        }

        department.setName(request.getName());
        department.setParentId(request.getParentId());
        department.setLevel(request.getLevel() != null ? request.getLevel() : department.getLevel());
        department.setLeaderId(request.getLeaderId());

        departmentRepository.save(department);
        log.info("edit department success, id: {}", request.getId());
    }

    @Override
    public void delete(String id) {
        Department department = departmentRepository.findById(id)
                .orElse(null);

        if (department == null) {
            // 部门不存在，视为删除成功
            return;
        }

        // 查找部门下的用户
        List<DepartmentUser> depUsers = departmentUserRepository.findByDepId(id);

        if (depUsers.isEmpty()) {
            // 部门下没有用户，可以直接删除
            departmentRepository.deleteById(id);
            log.info("delete department success, id: {}", id);
            return;
        }

        // 检查是否只有负责人
        if (depUsers.size() > 1 ||
                !depUsers.get(0).getUserId().equals(department.getLeaderId())) {
            throw new BusinessException("该部门下还存在用户，不能删除该部门");
        }

        // 只有负责人的情况下，删除部门前需要：
        // 1. 智能删除负���人（会检查是否在其他部门）
        // 2. 然后删除部门本身

        String leaderId = department.getLeaderId();

        // 删除负责人在当前部门的关联
        for (DepartmentUser du : depUsers) {
            if (du.getUserId().equals(leaderId)) {
                departmentUserRepository.deleteById(du.getId());
                break;
            }
        }

        // 如果有父部门，智能地从父部门删除该负责人
        // 关键：只有当负责人不在该父部门管辖的任何其他部门中时，才从父部门删除
        // 只有当部门存在父路径时才需要级联处理
        if (department.getParentPath() != null && !department.getParentPath().isEmpty()) {
            // 1. 解析出所有祖先部门ID，顺序：根→...→直接父
            List<String> parentIds = parseParentPath(department.getParentPath());

            // 2. 一次性查出全公司所有“部门-用户”关联，用于后续判断
            List<DepartmentUser> allUserDeps = departmentUserRepository.findAll();

            // 3. 过滤出负责人仍然所在的部门ID（排除掉当前正要删除的部门）
            Set<String> leaderDepIds = new HashSet<>();
            for (DepartmentUser ud : allUserDeps) {
                if (ud.getUserId().equals(leaderId) && !ud.getDepId().equals(id)) {
                    leaderDepIds.add(ud.getDepId());
                }
            }

            // 4. 情况1：负责人已经“无家可归”，直接从所有祖先部门里删掉他
            if (leaderDepIds.isEmpty()) {
                for (String parentId : parentIds) {
                    List<DepartmentUser> parentDepUsers = departmentUserRepository.findByDepId(parentId);
                    for (DepartmentUser pdu : parentDepUsers) {
                        if (pdu.getUserId().equals(leaderId)) {
                            departmentUserRepository.deleteById(pdu.getId());
                            break; // 每个祖先部门最多只有一条记录，删完就跳
                        }
                    }
                }
            } else {
                // 5. 情况2：负责人还在别的部门，需要“智能”判断：到底哪些祖先可以删
                // 5.1 先拿到所有部门快照，方便后面查ParentPath/ParentId
                List<Department> allDeps = departmentRepository.findAll();
                Map<String, Department> depMap = allDeps.stream()
                        .collect(Collectors.toMap(Department::getId, d -> d));

                // 5.2 把祖先顺序反转成“直接父→...→根”，自底向上逐级判断
                Collections.reverse(parentIds);

                for (String parentId : parentIds) {
                    // 5.3 假设这个祖先已经“用不上”负责人了
                    boolean stillUnderThisParent = false;

                    // 5.4 遍历负责人现存的每个部门，看是否仍受当前祖先管辖
                    for (String leaderDepId : leaderDepIds) {
                        // 跳过自己，避免误判
                        if (leaderDepId.equals(parentId)) {
                            continue;
                        }

                        Department leaderDep = depMap.get(leaderDepId);
                        if (leaderDep == null) {
                            continue; // 数据异常，忽略
                        }

                        // 判断方法1：祖先ID出现在部门ParentPath里
                        if (leaderDep.getParentPath() != null && leaderDep.getParentPath().contains(parentId)) {
                            stillUnderThisParent = true;
                            break;
                        }
                        // 判断方法2：部门的直接父就是当前祖先
                        if (parentId.equals(leaderDep.getParentId())) {
                            stillUnderThisParent = true;
                            break;
                        }
                    }

                    // 5.5 确实“用不上”了，就把负责人从这个祖先部门删掉
                    if (!stillUnderThisParent) {
                        List<DepartmentUser> parentDepUsers = departmentUserRepository.findByDepId(parentId);
                        for (DepartmentUser pdu : parentDepUsers) {
                            if (pdu.getUserId().equals(leaderId)) {
                                departmentUserRepository.deleteById(pdu.getId());
                                // 删完后，把该祖先ID从待检集合里移除，加速后续循环
                                leaderDepIds.remove(parentId);
                                break;
                            }
                        }
                    }
                }
            }
        }

        // 最后删除部门本身
        departmentRepository.deleteById(id);
        log.info("delete department success, id: {}", id);
    }

    @Override
    public void setDepartmentUsers(SetDepartmentUsersRequest request) {
        // 验证部门是否存在
        Department department = departmentRepository.findById(request.getDepId())
                .orElseThrow(() -> new BusinessException("部门不存在"));

        // 1. 获取当前部门的所有用户
        List<DepartmentUser> currentDepUsers = departmentUserRepository.findByDepId(request.getDepId());

        // 将当前用户ID转为set方便查找
        Set<String> currentUserSet = currentDepUsers.stream()
                .map(DepartmentUser::getUserId)
                .collect(Collectors.toSet());

        // 将新用户ID转为set方便查找
        Set<String> newUserSet = new HashSet<>(request.getUserIds() != null ? request.getUserIds() : new ArrayList<>());

        // 2. 找出需要���除的用户(在当前列表中但不在新列表中)
        for (DepartmentUser du : currentDepUsers) {
            if (!newUserSet.contains(du.getUserId())) {
                // 不能删除部门负责人
                if (du.getUserId().equals(department.getLeaderId())) {
                    continue;
                }
                // 使用级联删除方法
                try {
                    removeDepartmentUser(RemoveDepartmentUserRequest.builder()
                            .depId(request.getDepId())
                            .userId(du.getUserId())
                            .build());
                } catch (Exception e) {
                    // 记录错误但继续处理
                    log.warn("Failed to remove user {} from department {}: {}",
                            du.getUserId(), request.getDepId(), e.getMessage());
                }
            }
        }

        // 3. 找出需要添加的用户(在新列表中但不在当前列表中)
        for (String userId : newUserSet) {
            if (!currentUserSet.contains(userId)) {
                // 使用级联添加方法
                try {
                    addDepartmentUser(AddDepartmentUserRequest.builder()
                            .depId(request.getDepId())
                            .userId(userId)
                            .build());
                } catch (Exception e) {
                    // 如果是"已在部门中"的错误,忽略并继续
                    if (e.getMessage() != null && e.getMessage().contains("已在此部门中")) {
                        continue;
                    }
                    // 其他错误也继续处理
                    log.warn("Failed to add user {} to department {}: {}",
                            userId, request.getDepId(), e.getMessage());
                }
            }
        }

        log.info("set department users success, depId: {}, userCount: {}",
                request.getDepId(), newUserSet.size());
    }

    @Override
    public void addDepartmentUser(AddDepartmentUserRequest request) {
        // 验证部门是否存在
        Department department = departmentRepository.findById(request.getDepId())
                .orElseThrow(() -> new BusinessException("部门不存在"));

        // 验证用户是否存在
        userRepository.findById(request.getUserId())
                .orElseThrow(() -> new BusinessException("用户不存在"));

        // 检查用户是否已在该部门
        List<DepartmentUser> depUsers = departmentUserRepository.findByDepId(request.getDepId());
        for (DepartmentUser du : depUsers) {
            if (du.getUserId().equals(request.getUserId())) {
                throw new BusinessException("该用户已在此部门中");
            }
        }

        // 1. 添加用户到当前部门
        DepartmentUser depUser = new DepartmentUser();
        depUser.setDepId(request.getDepId());
        depUser.setUserId(request.getUserId());
        departmentUserRepository.save(depUser);

        // 2. 如果有上级部门，将用户也添加到所有上级部门
        if (department.getParentPath() != null && !department.getParentPath().isEmpty()) {
            List<String> parentIds = parseParentPath(department.getParentPath());

            for (String parentId : parentIds) {
                // 检查用户是否已在上级部门中
                List<DepartmentUser> parentDepUsers = departmentUserRepository.findByDepId(parentId);
                boolean exists = parentDepUsers.stream()
                        .anyMatch(pdu -> pdu.getUserId().equals(request.getUserId()));

                // 如果不存在则添加
                if (!exists) {
                    DepartmentUser parentDepUser = new DepartmentUser();
                    parentDepUser.setDepId(parentId);
                    parentDepUser.setUserId(request.getUserId());
                    departmentUserRepository.save(parentDepUser);
                }
            }
        }

        log.info("add department user success, depId: {}, userId: {}",
                request.getDepId(), request.getUserId());
    }

    @Override
    public void removeDepartmentUser(RemoveDepartmentUserRequest request) {
        // 验证部门是否存在
        Department department = departmentRepository.findById(request.getDepId())
                .orElseThrow(() -> new BusinessException("部门不存在"));

        // 不能删除部门负责人
        if (request.getUserId().equals(department.getLeaderId())) {
            throw new BusinessException("不能删除部门负责人");
        }

        // 查找用户在该部门的关联记录
        List<DepartmentUser> depUsers = departmentUserRepository.findByDepId(request.getDepId());
        DepartmentUser targetDepUser = depUsers.stream()
                .filter(du -> du.getUserId().equals(request.getUserId()))
                .findFirst()
                .orElse(null);

        if (targetDepUser == null) {
            throw new BusinessException("该用户不在此部门中");
        }

        // 1. 删除用户与当前部门的关联
        departmentUserRepository.deleteById(targetDepUser.getId());

        // 2. 如果有上级部门，需要智能地从上级部门删除该用户
        // 关键：只有当用户不在该父部门管辖的任何其他部门中时，才从父部门删除
        if (department.getParentPath() != null && !department.getParentPath().isEmpty()) {
            // 解析父路径获取所有上级部门ID
            List<String> parentIds = parseParentPath(department.getParentPath());

            // 查询该用户在所有部门中的关联（用于判断用户还在哪些部门）
            List<DepartmentUser> allUserDeps = departmentUserRepository.findAll();

            // 获取该用户当前所在的所有部门ID（排除刚删除的部门）
            Set<String> userDepIds = new HashSet<>();
            for (DepartmentUser ud : allUserDeps) {
                if (ud.getUserId().equals(request.getUserId()) && !ud.getDepId().equals(request.getDepId())) {
                    userDepIds.add(ud.getDepId());
                }
            }

            // 用户已不在任何部门，需从所有祖先部门中清理残留记录，避免脏数据
            if (userDepIds.isEmpty()) {
                for (String parentId : parentIds) {
                    departmentUserRepository.findByDepId(parentId).stream()
                            .filter(pdu -> pdu.getUserId().equals(request.getUserId()))
                            .findFirst()
                            .ifPresent(pdu -> departmentUserRepository.deleteById(pdu.getId()));
                }
            } else {
                // 获取所有部门信息（用于检查部门的ParentPath）
                List<Department> allDeps = departmentRepository.findAll();

                // 构建部门ID到部门的映射
                Map<String, Department> depMap = allDeps.stream()
                        .collect(Collectors.toMap(Department::getId, d -> d));

                // 关键修复：反转parentIds顺序，从近到远逐级处理
                // parseParentPath返回的是从远到近的顺序，需要反转
                Collections.reverse(parentIds);

                // 1. 自底向上逐个扫描祖先部门（最近祖先在前）
                for (String parentId : parentIds) {
                    // 2. 假设当前祖先部门下已经没有该用户
                    boolean stillUnderThisParent = false;

                    // 3. 遍历用户仍然存在的所有部门，判断这些部门是否仍受当前祖先部门管辖
                    for (String userDepId : userDepIds) {
                        // 3.1 跳过“自己检查自己”的情况
                        if (userDepId.equals(parentId)) {
                            continue;
                        }

                        // 3.2 拿到用户所在部门的实体信息
                        Department userDep = depMap.get(userDepId);
                        if (userDep == null) {
                            continue;
                        }

                        // 3.3 管辖判定①：祖先部门的ID出现在该部门的ParentPath里（间接子孙）
                        if (userDep.getParentPath() != null && userDep.getParentPath().contains(parentId)) {
                            stillUnderThisParent = true;
                            break;
                        }
                        // 3.4 管辖判定②：该部门的直接父部门就是当前祖先（直接子孙）
                        if (parentId.equals(userDep.getParentId())) {
                            stillUnderThisParent = true;
                            break;
                        }
                    }

                    // 4. 如果确认该祖先部门下已无用户，则删除用户在该祖先部门的关联记录
                    if (!stillUnderThisParent) {
                        // 4.1 查出祖先部门的所有用户关联
                        List<DepartmentUser> parentDepUsers = departmentUserRepository.findByDepId(parentId);
                        for (DepartmentUser pdu : parentDepUsers) {
                            // 4.2 找到该用户对应的记录并删除
                            if (pdu.getUserId().equals(request.getUserId())) {
                                departmentUserRepository.deleteById(pdu.getId());
                                // 4.3 删除成功后，把该祖先部门从待检集合里移除，后续循环可跳过
                                userDepIds.remove(parentId);
                                break;
                            }
                        }
                    }
                }
            }
        }

        log.info("remove department user success, depId: {}, userId: {}",
                request.getDepId(), request.getUserId());
    }

    @Override
    public DepartmentResponse departmentUserInfo(String userId) {
        // 根据用户ID查找用户所属的部门关联
        List<DepartmentUser> depUsers = departmentUserRepository.findByUserId(userId);
        if (depUsers == null || depUsers.isEmpty()) {
            throw new BusinessException("用户未关联任何部门");
        }
        DepartmentUser depUser = depUsers.get(0);

        // 根据部门ID查找部门信息
        Department department = departmentRepository.findById(depUser.getDepId())
                .orElseThrow(() -> new BusinessException("用户关联的部门不存在"));

        // 如果是根部门，直接返回
        if (department.getParentPath() == null || department.getParentPath().isEmpty()) {
            return buildDepartmentResponse(department);
        }

        // 解析父路径，获取所有上级部门ID
        List<String> parentIds = parseParentPath(department.getParentPath());
        List<Department> parentDeps = departmentRepository.findByIdIn(parentIds);
        Map<String, Department> depMap = parentDeps.stream()
                .collect(Collectors.toMap(Department::getId, d -> d));

        // 构建完整的部门层级结构
        DepartmentResponse root = null;
        DepartmentResponse node = null;

        for (String id : parentIds) {
            Department dep = depMap.get(id);
            if (dep == null) {
                continue;
            }

            if (root == null) {
                // 第一个父部门作为根节点
                root = buildDepartmentResponse(dep);
                node = root;
                continue;
            }

            // 构建层级关系
            DepartmentResponse tmp = buildDepartmentResponse(dep);
            if (node.getChild() == null) {
                node.setChild(new ArrayList<>());
            }
            node.getChild().add(tmp);
            node = tmp;
        }

        // 将用户直接关联的部门添加为最后一级
        if (node != null) {
            if (node.getChild() == null) {
                node.setChild(new ArrayList<>());
            }
            node.getChild().add(buildDepartmentResponse(department));
        }

        return root;
    }

    /**
     * 递归构建部门树结构
     */
    private void buildTree(List<DepartmentResponse> rootDep,
                           Map<String, List<DepartmentResponse>> groupDep) {
        for (DepartmentResponse dep : rootDep) {
            String path = buildParentPath(dep.getParentPath(), dep.getId());

            List<DepartmentResponse> children = groupDep.get(path);
            if (children != null && !children.isEmpty()) {
                buildTree(children, groupDep);
                dep.setChild(children);
            }
        }
    }

    /**
     * 构建父路径
     */
    private String buildParentPath(String parentPath, String id) {
        if (parentPath == null || parentPath.isEmpty()) {
            return ":" + id;
        }
        return parentPath + ":" + id;
    }

    /**
     * 解析父路径
     */
    private List<String> parseParentPath(String parentPath) {
        if (parentPath == null || parentPath.isEmpty()) {
            return new ArrayList<>();
        }
        String[] parts = parentPath.split(":");
        // 跳过第一个空元素（类似Go版本的res[1:]）
        return Arrays.stream(parts)
                .skip(1)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    /**
     * 构建部门响应对象
     */
    private DepartmentResponse buildDepartmentResponse(Department department) {
        return DepartmentResponse.builder()
                .id(department.getId())
                .name(department.getName())
                .parentId(department.getParentId())
                .parentPath(department.getParentPath())
                .level(department.getLevel())
                .leaderId(department.getLeaderId())
                .count(department.getCount())
                .build();
    }
}