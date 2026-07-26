package com.sellm.clazz;

import com.sellm.child.Child;
import com.sellm.child.ChildRepository;
import com.sellm.clazz.dto.RosterStudentResponse;
import com.sellm.common.BusinessException;
import com.sellm.common.ErrorCode;
import com.sellm.common.Result;
import com.sellm.parent.ParentProfileMapper;
import com.sellm.security.AuthPrincipal;
import com.sellm.security.CurrentUser;
import com.sellm.security.Role;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/** 班级花名册维护(仅管理员/超管):列名册 / 加学生 / 移除 / 一键回填。 */
@RestController
@RequestMapping("/api/classes/{classId}/roster")
public class ClassRosterController {

    private final ClassStudentMapper rosterMapper;
    private final ChildRepository childRepository;
    private final ClazzRepository clazzRepository;
    private final ParentProfileMapper parentProfileMapper;
    private final ClassProfileService classProfileService;
    private final CurrentUser currentUser;

    public ClassRosterController(ClassStudentMapper rosterMapper, ChildRepository childRepository,
                                 ClazzRepository clazzRepository, ParentProfileMapper parentProfileMapper,
                                 ClassProfileService classProfileService, CurrentUser currentUser) {
        this.rosterMapper = rosterMapper;
        this.childRepository = childRepository;
        this.clazzRepository = clazzRepository;
        this.parentProfileMapper = parentProfileMapper;
        this.classProfileService = classProfileService;
        this.currentUser = currentUser;
    }

    /** 列名册(管理员视角,含真实姓名)。schoolYear/semester 可选过滤。 */
    @GetMapping
    public Result<List<RosterStudentResponse>> list(@PathVariable Long classId,
                                                    @RequestParam(required = false) String schoolYear,
                                                    @RequestParam(required = false) String semester) {
        AuthPrincipal me = currentUser.require();
        requireClassManage(me, classId);
        List<RosterStudentResponse> out = new ArrayList<>();
        for (Long childId : rosterMapper.findChildIdsByClass(classId, schoolYear, semester)) {
            Child c = childRepository.findById(childId);
            if (c != null) {
                out.add(new RosterStudentResponse(c.getId(), c.getName(),
                    c.getDisorderType(), c.getDisorderLevel()));
            }
        }
        return Result.ok(out);
    }

    /** 加入单个学生(幂等:已在名册则跳过)。 */
    @PostMapping("/{childId}")
    public Result<Void> add(@PathVariable Long classId, @PathVariable Long childId,
                            @RequestParam(required = false) String schoolYear,
                            @RequestParam(required = false) String semester) {
        AuthPrincipal me = currentUser.require();
        requireClassManage(me, classId);
        Child c = childRepository.findById(childId);
        if (c == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "儿童档案不存在");
        }
        requireSameOrg(me, c.getOrgId());
        if (rosterMapper.existsInClass(classId, childId, schoolYear, semester) == 0) {
            rosterMapper.insert(classId, childId, schoolYear, semester);
            classProfileService.evictClass(classId);
        }
        return Result.ok(null);
    }

    /** 移除单个学生。 */
    @DeleteMapping("/{childId}")
    public Result<Void> remove(@PathVariable Long classId, @PathVariable Long childId,
                               @RequestParam(required = false) String schoolYear,
                               @RequestParam(required = false) String semester) {
        AuthPrincipal me = currentUser.require();
        requireClassManage(me, classId);
        rosterMapper.deleteOne(classId, childId, schoolYear, semester);
        classProfileService.evictClass(classId);
        return Result.ok(null);
    }

    /** 一键回填:从 parent_profile.class_id 导入该班已建档学生(幂等,返回新增数)。 */
    @PostMapping("/backfill")
    public Result<Integer> backfill(@PathVariable Long classId,
                                    @RequestParam(required = false) String schoolYear,
                                    @RequestParam(required = false) String semester) {
        AuthPrincipal me = currentUser.require();
        requireClassManage(me, classId);
        int added = 0;
        for (Long childId : parentProfileMapper.findChildIdsByClassId(classId)) {
            if (rosterMapper.existsInClass(classId, childId, schoolYear, semester) == 0) {
                rosterMapper.insert(classId, childId, schoolYear, semester);
                added++;
            }
        }
        if (added > 0) {
            classProfileService.evictClass(classId);
        }
        return Result.ok(added);
    }

    /** 校验:班级存在 + 本机构 + 管理员/超管。 */
    private void requireClassManage(AuthPrincipal me, Long classId) {
        if (me.getRole() != Role.MANAGER && me.getRole() != Role.SUPER_ADMIN) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "仅管理员可维护班级名册");
        }
        Clazz clazz = clazzRepository.findById(classId);
        if (clazz == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "班级不存在");
        }
        if (me.getRole() != Role.SUPER_ADMIN
                && (clazz.getOrgId() == null || !clazz.getOrgId().equals(me.getOrgId()))) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "无权操作他机构班级");
        }
    }

    private void requireSameOrg(AuthPrincipal me, Long orgId) {
        if (me.getRole() != Role.SUPER_ADMIN && (orgId == null || !orgId.equals(me.getOrgId()))) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "不能操作他机构学生");
        }
    }
}
