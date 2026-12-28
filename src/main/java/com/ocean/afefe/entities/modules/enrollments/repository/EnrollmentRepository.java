package com.ocean.afefe.entities.modules.enrollments.repository;

import com.ocean.afefe.entities.modules.auth.models.Organization;
import com.ocean.afefe.entities.modules.auth.models.User;
import com.ocean.afefe.entities.modules.auth.models.UserType;
import com.ocean.afefe.entities.modules.contents.models.Course;
import com.ocean.afefe.entities.modules.contents.models.Instructor;
import com.ocean.afefe.entities.modules.enrollments.models.Enrollment;
import com.ocean.afefe.entities.modules.enrollments.models.EnrollmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID>,
        QuerydslPredicateExecutor<Enrollment>, JpaSpecificationExecutor<Enrollment> {

    Optional<Enrollment> findByUserAndCourseAndStatus(User user, Course course, EnrollmentStatus status);

    Optional<Enrollment> findByUserAndCourse(User user, Course course);

    List<Enrollment> findByUserAndCourse_IdIn(User user, Collection<UUID> courseIds);

    /** Locks the row so concurrent progress updates for one enrollment run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Enrollment e where e.id = :id")
    Optional<Enrollment> findByIdForUpdate(@Param("id") UUID id);

    long countByCourse(Course course);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.ownerInstructor = :instructor")
    long countDistinctStudentsByInstructor(@Param("instructor") Instructor instructor);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.ownerInstructor = :instructor AND e.startedAt >= :after")
    long countDistinctLearnersByInstructorAndStartedAtAfter(@Param("instructor") Instructor instructor, @Param("after") Instant after);

    Page<Enrollment> findByCourse_OwnerInstructor(Instructor instructor, Pageable pageable);

    long countByCourse_OwnerInstructorAndStatus(Instructor instructor, EnrollmentStatus status);

    @Query("SELECT e FROM Enrollment e " +
           "JOIN FETCH e.user " +
           "JOIN FETCH e.course " +
           "WHERE e.course.id = :courseId " +
           "AND e.course.ownerInstructor = :instructor " +
           "ORDER BY e.startedAt DESC")
    Page<Enrollment> findByCourseIdAndOwnerInstructorOrderByStartedAtDesc(
            @Param("courseId") UUID courseId,
            @Param("instructor") Instructor instructor,
            Pageable pageable);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.id = :courseId AND e.startedAt >= :after")
    long countDistinctLearnersByCourseIdAndStartedAtAfter(@Param("courseId") UUID courseId, @Param("after") Instant after);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.id = :courseId AND e.startedAt <= :date")
    long countDistinctLearnersByCourseIdAndStartedAtToDate(@Param("courseId") UUID courseId, @Param("date") Instant date);

    @Query("""
        SELECT COUNT(DISTINCT e.user.id)
        FROM Enrollment e
        WHERE e.course.id = :courseId
          AND e.status = com.ocean.afefe.entities.modules.enrollments.models.EnrollmentStatus.COMPLETED
    """)
    long countDistinctCompletedLearnersByCourseId(@Param("courseId") UUID courseId);

    @Query("""
        SELECT DISTINCT e.course.id
        FROM Enrollment e
        WHERE e.course.org = :org
          AND e.course.status = com.ocean.afefe.entities.modules.contents.models.CourseStatus.PUBLISHED
          AND e.user.id IN :userIds
    """)
    List<UUID> findDistinctPublishedCourseIdsByOrgAndUserIds(
            @Param("org") Organization org,
            @Param("userIds") Collection<UUID> userIds
    );

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.ownerInstructor = :instructor AND e.startedAt <= :date")
    long countDistinctLearnersByInstructorAndStartedAtToDate(@Param("instructor") Instructor instructor, @Param("date") Instant date);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.org = :org AND e.startedAt <= :date")
    long countDistinctLearnersByOrgAndStartedAtToDate(@Param("org") Organization org, @Param("date") Instant date);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.org = :org AND e.startedAt >= :after")
    long countDistinctLearnersByOrgAndStartedAtAfter(@Param("org") Organization org, @Param("after") Instant after);

    @Query("SELECT COUNT(DISTINCT e.user.id) FROM Enrollment e WHERE e.course.id IN :courseIds AND e.startedAt <= :date")
    long countDistinctLearnersByCourseIdsAndStartedAtToDate(
            @Param("courseIds") Collection<UUID> courseIds,
            @Param("date") Instant date);

    @Query("""
        SELECT COUNT(DISTINCT e.user.id)
        FROM Enrollment e
        WHERE e.course.ownerInstructor = :instructor
          AND e.status = com.ocean.afefe.entities.modules.enrollments.models.EnrollmentStatus.COMPLETED
          AND e.completedAt >= :startDate
          AND e.completedAt < :endDate
    """)
    long countDistinctCompletedLearnersByInstructorAndCompletedAtBetween(
            @Param("instructor") Instructor instructor,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COUNT(DISTINCT e.user.id)
        FROM Enrollment e
        WHERE e.course.org = :org
          AND e.status = com.ocean.afefe.entities.modules.enrollments.models.EnrollmentStatus.COMPLETED
          AND e.completedAt >= :startDate
          AND e.completedAt < :endDate
    """)
    long countDistinctCompletedLearnersByOrgAndCompletedAtBetween(
            @Param("org") Organization org,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT e.currentModule.id, COUNT(DISTINCT e.user.id)
        FROM Enrollment e
        WHERE e.course.id = :courseId
          AND e.status != 'COMPLETED'
          AND e.startedAt >= :startDate
          AND e.startedAt <= :endDate
        GROUP BY e.currentModule.id
    """)
    List<Object[]> countDropOffLearnersByModuleAndCourseIdAndStartedAtBetween(
            @Param("courseId") UUID courseId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    boolean existsByUserAndCourseAndStatusIn(User user, Course course, List<EnrollmentStatus> status);

    /**
     * Distinct org learners with at least one enrollment on a course in the given learning paths (same org).
     */
    @Query("""
        SELECT lp.id, COUNT(DISTINCT e.user.id)
        FROM LearningPathNode n
        JOIN n.learningPath lp
        JOIN Enrollment e
        WHERE e.course = n.course AND e.org = lp.org
          AND lp.id IN :pathIds
          AND lp.org = :org
        GROUP BY lp.id
        """)
    List<Object[]> countDistinctLearnersGroupedByLearningPathIds(
            @Param("pathIds") Collection<UUID> pathIds,
            @Param("org") Organization org);

    Page<Enrollment> findByUser_IdOrderByStartedAtDesc(UUID userId, Pageable pageable);

    Page<Enrollment> findByUser_IdAndStatusOrderByStartedAtDesc(UUID userId, EnrollmentStatus status, Pageable pageable);

    @Query("SELECT e.user.id, AVG(e.progressPercent) FROM Enrollment e WHERE e.user.id IN :userIds GROUP BY e.user.id")
    List<Object[]> averageProgressPercentGroupedByUserIds(@Param("userIds") Collection<UUID> userIds);

    @Query("SELECT AVG(e.progressPercent) FROM Enrollment e WHERE e.user.userType = :ut")
    Double averageProgressPercentForUserType(@Param("ut") UserType ut);

    @Query("SELECT AVG(e.progressPercent) FROM Enrollment e WHERE e.user.userType = :ut AND e.startedAt >= :start AND e.startedAt < :end")
    Double averageProgressPercentForUserTypeStartedBetween(
            @Param("ut") UserType ut,
            @Param("start") Instant start,
            @Param("end") Instant end);

    long countByUser_Id(UUID userId);

    long countByUser_IdAndStatusIn(UUID userId, Collection<EnrollmentStatus> statuses);

    @Query("""
            SELECT COUNT(e)
            FROM Enrollment e
            JOIN e.user u
            WHERE u.userType = :ut
              AND e.status = com.ocean.afefe.entities.modules.enrollments.models.EnrollmentStatus.COMPLETED
              AND e.completedAt >= :start
              AND e.completedAt < :end
            """)
    long countCompletedEnrollmentsBetweenForLearners(
            @Param("ut") UserType ut,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query("""
            SELECT COUNT(e)
            FROM Enrollment e
            JOIN e.user u
            WHERE u.userType = :ut
              AND e.startedAt >= :start
              AND e.startedAt < :end
            """)
    long countEnrollmentsStartedBetweenForLearners(
            @Param("ut") UserType ut,
            @Param("start") Instant start,
            @Param("end") Instant end
    );

    @Query("""
            SELECT AVG(COALESCE(e.progressPercent, 0))
            FROM Enrollment e
            WHERE e.org = :org
              AND e.user.id = :userId
              AND e.course.id IN :courseIds
            """)
    Double averageProgressPercentByUserOrgAndCourseIds(
            @Param("org") Organization org,
            @Param("userId") UUID userId,
            @Param("courseIds") Collection<UUID> courseIds
    );

    @Query("""
            SELECT e.user.id, AVG(COALESCE(e.progressPercent, 0))
            FROM Enrollment e
            WHERE e.org = :org
              AND e.user.id IN :userIds
              AND e.course.id IN :courseIds
            GROUP BY e.user.id
            """)
    List<Object[]> averageProgressPercentGroupedByUserIdsForCourses(
            @Param("org") Organization org,
            @Param("userIds") Collection<UUID> userIds,
            @Param("courseIds") Collection<UUID> courseIds
    );

    @Query("""
            SELECT e FROM Enrollment e
            JOIN FETCH e.course
            WHERE e.org = :org AND e.user.id = :userId AND e.course.id IN :courseIds
            """)
    List<Enrollment> findByOrgAndUser_IdAndCourse_IdIn(
            @Param("org") Organization org,
            @Param("userId") UUID userId,
            @Param("courseIds") Collection<UUID> courseIds
    );

    long countByUser_IdAndStatusNot(UUID userId, EnrollmentStatus status);

    /**
     * Path assignees with a non-completed enrollment on a path course (drop-off at that course).
     */
    @Query("""
            SELECT COUNT(DISTINCT e.user.id)
            FROM Enrollment e
            INNER JOIN LearningPathEnrollment lpe
              ON lpe.user = e.user AND lpe.organization = e.org AND lpe.learningPath.id = :learningPathId
            WHERE e.course.id = :courseId
              AND e.org = :org
              AND e.status <> com.ocean.afefe.entities.modules.enrollments.models.EnrollmentStatus.COMPLETED
              AND (:startedAfter IS NULL OR e.startedAt >= :startedAfter)
              AND (:startedBefore IS NULL OR e.startedAt < :startedBefore)
            """)
    long countDistinctDropOffLearnersForPathCourse(
            @Param("learningPathId") UUID learningPathId,
            @Param("courseId") UUID courseId,
            @Param("org") Organization org,
            @Param("startedAfter") Instant startedAfter,
            @Param("startedBefore") Instant startedBefore);
}
