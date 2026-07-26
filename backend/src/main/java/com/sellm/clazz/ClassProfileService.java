package com.sellm.clazz;

import com.sellm.child.Child;
import com.sellm.child.ChildAnonProfileService;
import com.sellm.child.ChildRepository;
import com.sellm.child.dto.ChildAnonProfileResponse;
import com.sellm.clazz.dto.ClassProfileResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 班级学情快照装配:取花名册 → 每生装配脱敏画像 → 按障碍等级聚合人数构成。
 * 全程只产脱敏聚合,明文不出本服务(复用 ChildAnonProfileService 的脱敏红线)。
 *
 * <p>P1.5 缓存:班级+学年学期在一学期内稳定,加进程内 TTL 缓存(默认 10 分钟),
 * 名册增删主动失效(evict),评估变更靠 TTL 兜底。零新依赖(单体 backend 够用)。
 */
@Service
public class ClassProfileService {

    private static final long TTL_MILLIS = 10 * 60 * 1000L;

    private final ClassStudentMapper classStudentMapper;
    private final ChildRepository childRepository;
    private final ChildAnonProfileService anonProfileService;

    /** key=classId|schoolYear|semester → (快照, 过期时刻)。 */
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    private record Cached(ClassProfileResponse snapshot, long expireAt) {}

    public ClassProfileService(ClassStudentMapper classStudentMapper, ChildRepository childRepository,
                               ChildAnonProfileService anonProfileService) {
        this.classStudentMapper = classStudentMapper;
        this.childRepository = childRepository;
        this.anonProfileService = anonProfileService;
    }

    private static String cacheKey(Long classId, String schoolYear, String semester) {
        return classId + "|" + (schoolYear == null ? "" : schoolYear) + "|" + (semester == null ? "" : semester);
    }

    /** 名册变更时失效该班全部学年学期的缓存(按 classId 前缀清)。 */
    public void evictClass(Long classId) {
        String prefix = classId + "|";
        cache.keySet().removeIf(k -> k.startsWith(prefix));
    }

    /** 带 TTL 缓存:命中且未过期直接返回,否则重算并回填。 */
    public ClassProfileResponse build(Clazz clazz, String schoolYear, String semester) {
        String key = cacheKey(clazz.getId(), schoolYear, semester);
        long now = System.currentTimeMillis();
        Cached hit = cache.get(key);
        if (hit != null && hit.expireAt() > now) {
            return hit.snapshot();
        }
        ClassProfileResponse fresh = computeProfile(clazz, schoolYear, semester);
        cache.put(key, new Cached(fresh, now + TTL_MILLIS));
        return fresh;
    }

    private ClassProfileResponse computeProfile(Clazz clazz, String schoolYear, String semester) {
        List<Long> childIds = classStudentMapper.findChildIdsByClass(clazz.getId(), schoolYear, semester);
        List<ChildAnonProfileResponse> students = new ArrayList<>();
        int severe = 0, moderate = 0, mild = 0, other = 0;
        for (Long childId : childIds) {
            Child c = childRepository.findById(childId);
            if (c == null) {
                continue;   // 花名册引用了已删档案,跳过
            }
            students.add(anonProfileService.build(c));   // 脱敏装配(残留 PII 硬阻断)
            switch (classifyLevel(c.getDisorderLevel())) {
                case "severe": severe++; break;
                case "moderate": moderate++; break;
                case "mild": mild++; break;
                default: other++; break;
            }
        }
        ClassProfileResponse.Composition comp =
            new ClassProfileResponse.Composition(students.size(), severe, moderate, mild, other);
        return new ClassProfileResponse(clazz.getId(), clazz.getName(), schoolYear, semester, comp, students);
    }

    /** 按障碍等级自由文本归类(轻/中/重);缺失或无法识别归 other。 */
    private String classifyLevel(String level) {
        if (level == null || level.isBlank()) {
            return "other";
        }
        // 重度优先(极重度含"重";ASD 三级/非常大量支持归重)
        if (level.contains("重") || level.contains("三级") || level.contains("非常大量")) {
            return "severe";
        }
        if (level.contains("中") || level.contains("二级") || level.contains("大量")) {
            return "moderate";
        }
        if (level.contains("轻") || level.contains("一级") || level.contains("需支持")) {
            return "mild";
        }
        return "other";
    }
}
