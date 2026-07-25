package com.sellm.clazz;

import com.sellm.clazz.dto.TeachingAssignmentResponse;
import com.sellm.common.Result;
import com.sellm.security.AuthPrincipal;
import com.sellm.security.CurrentUser;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/** 任课安排查询。教案生成据当前教师 + 学科 + 学期自动解析所教班级。 */
@RestController
@RequestMapping("/api/teaching-assignments")
public class TeachingAssignmentController {

    private final TeachingAssignmentRepository repository;
    private final ClazzRepository clazzRepository;
    private final CurrentUser currentUser;

    public TeachingAssignmentController(TeachingAssignmentRepository repository,
                                        ClazzRepository clazzRepository, CurrentUser currentUser) {
        this.repository = repository;
        this.clazzRepository = clazzRepository;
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
}
