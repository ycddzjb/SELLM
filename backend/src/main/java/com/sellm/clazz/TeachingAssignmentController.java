package com.sellm.clazz;

import com.sellm.clazz.dto.TeachingAssignmentRequest;
import com.sellm.clazz.dto.TeachingAssignmentResponse;
import com.sellm.common.BusinessException;
import com.sellm.common.ErrorCode;
import com.sellm.common.Result;
import com.sellm.security.AuthPrincipal;
import com.sellm.security.CurrentUser;
import com.sellm.security.Role;
import com.sellm.user.AppUser;
import com.sellm.user.UserRepository;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/** 任课安排:查询(教案自动解析班级)+ 管理员维护(增/查/删)。 */
@RestController
@RequestMapping("/api/teaching-assignments")
public class TeachingAssignmentController {

    private final TeachingAssignmentRepository repository;
    private final ClazzRepository clazzRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;

    public TeachingAssignmentController(TeachingAssignmentRepository repository,
                                        ClazzRepository clazzRepository, UserRepository userRepository,
                                        CurrentUser currentUser) {
        this.repository = repository;
        this.clazzRepository = clazzRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
    }

    /** 当前教师本学期教某学科的任课安排(subject/year/semester 可选过滤)。 */
    @GetMapping("/mine")
    public Result<List<TeachingAssignmentResponse>> mine(
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String schoolYear,
            @RequestParam(required = false) String semester) {
        AuthPrincipal me = currentUser.require();
        List<TeachingAssignmentResponse> out = new ArrayList<>();
        for (TeachingAssignment a : repository.findByTeacher(me.getUserId(), subject, schoolYear, semester)) {
            Clazz c = clazzRepository.findById(a.getClassId());
            String className = c == null ? null : c.getName();
            out.add(new TeachingAssignmentResponse(a.getId(), a.getClassId(), className,
                a.getSubject(), a.getSchoolYear(), a.getSemester()));
        }
        return Result.ok(out);
    }

    /** 某班级的全部任课安排(管理员维护视图,带教师名)。 */
    @GetMapping("/by-class/{classId}")
    public Result<List<TeachingAssignmentResponse>> byClass(@PathVariable Long classId) {
        AuthPrincipal me = currentUser.require();
        Clazz clazz = clazzRepository.findById(classId);
        if (clazz == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "班级不存在");
        }
        checkOrgAccess(me, clazz);
        List<TeachingAssignmentResponse> out = new ArrayList<>();
        for (TeachingAssignment a : repository.findByClass(classId)) {
            AppUser t = userRepository.findById(a.getTeacherUserId());
            String teacherName = t == null ? null : t.getUsername();
            out.add(new TeachingAssignmentResponse(a.getId(), a.getClassId(), clazz.getName(),
                a.getTeacherUserId(), teacherName, a.getSubject(), a.getSchoolYear(), a.getSemester()));
        }
        return Result.ok(out);
    }

    /** 新建任课安排(仅管理员/超管;班级须本机构,教师须本机构 TEACHER)。 */
    @PostMapping
    public Result<Long> create(@RequestBody TeachingAssignmentRequest req) {
        AuthPrincipal me = currentUser.require();
        requireManager(me);
        if (req.getClassId() == null || req.getTeacherUserId() == null
                || req.getSubject() == null || req.getSubject().isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "班级、教师、学科必填");
        }
        Clazz clazz = clazzRepository.findById(req.getClassId());
        if (clazz == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "班级不存在");
        }
        checkOrgAccess(me, clazz);
        AppUser teacher = userRepository.findById(req.getTeacherUserId());
        if (teacher == null || teacher.getRole() != Role.TEACHER) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "任课人须为教师");
        }
        if (me.getRole() != Role.SUPER_ADMIN
                && (teacher.getOrgId() == null || !teacher.getOrgId().equals(me.getOrgId()))) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "不能指派他机构教师");
        }
        TeachingAssignment a = repository.save(new TeachingAssignment(null,
            req.getTeacherUserId(), req.getClassId(), req.getSubject(),
            req.getSchoolYear(), req.getSemester(), clazz.getOrgId()));
        return Result.ok(a.getId());
    }

    /** 删除任课安排(仅管理员/超管;须本机构)。 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        AuthPrincipal me = currentUser.require();
        requireManager(me);
        TeachingAssignment a = repository.findById(id);
        if (a == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "任课安排不存在");
        }
        Clazz clazz = clazzRepository.findById(a.getClassId());
        if (clazz != null) {
            checkOrgAccess(me, clazz);
        }
        repository.deleteById(id);
        return Result.ok(null);
    }

    private void requireManager(AuthPrincipal me) {
        if (me.getRole() != Role.MANAGER && me.getRole() != Role.SUPER_ADMIN) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "仅管理员可维护任课安排");
        }
    }

    /** 行级:管理员只能操作本机构班级;超管放行任意。 */
    private void checkOrgAccess(AuthPrincipal me, Clazz clazz) {
        if (me.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (clazz.getOrgId() == null || !clazz.getOrgId().equals(me.getOrgId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "无权操作他机构班级");
        }
    }
}
