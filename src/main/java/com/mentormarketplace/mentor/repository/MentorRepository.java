package com.mentormarketplace.mentor.repository;

import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.user.model.AccountStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MentorRepository extends JpaRepository<Mentor, UUID>, JpaSpecificationExecutor<Mentor> {

    Optional<Mentor> findByUserId(UUID userId);

    @Query("""
            select m
            from Mentor m
            left join fetch m.user
            where upper(m.verificationStatus) = upper(:status)
            """)
    List<Mentor> findByVerificationStatusIgnoreCase(
            @Param("status") String status
    );

    @Query("""
            select distinct m
            from Mentor m
            left join fetch m.expertise
            where m.user.id = :userId
            """)
    Optional<Mentor> findByUserIdWithExpertise(@Param("userId") UUID userId);

    @Query("""
            select distinct m
            from Mentor m
            left join fetch m.expertise
            left join fetch m.user
            where m.id = :mentorId
            """)
    Optional<Mentor> findByIdWithExpertise(@Param("mentorId") UUID mentorId);

    @Query("""
            select distinct m
            from Mentor m
            join fetch m.expertise e
            left join fetch m.user
            where e.category = :category
              and e.subcategory = :subcategory
            """)
    List<Mentor> findByExpertiseCategoryAndSubcategory(
            @Param("category") String category,
            @Param("subcategory") String subcategory
    );

    @Query("""
            select distinct m
            from Mentor m
            join fetch m.expertise e
            left join fetch m.user
            where lower(e.category) = lower(:category)
            """)
    List<Mentor> findByExpertiseCategory(@Param("category") String category);

    long countByVerificationStatusIgnoreCase(String verificationStatus);

    @Query("""
            select count(m) from Mentor m
            where upper(m.verificationStatus) = upper(:status)
              and m.user.accountStatus = :accountStatus
            """)
    long countByVerificationStatusAndAccountStatus(
            @Param("status") String status,
            @Param("accountStatus") AccountStatus accountStatus
    );

    @Query("""
            select count(m) from Mentor m
            where m.verificationNeedsMoreInfo = true
            """)
    long countNeedsMoreInfo();

    @Query("""
            select m from Mentor m
            left join fetch m.user
            where m.verificationNeedsMoreInfo = true
            order by m.updatedAt asc
            """)
    List<Mentor> findNeedsMoreInfo();

    @Query("""
            select m from Mentor m
            left join fetch m.user
            where upper(m.verificationStatus) = upper(:status)
            order by m.updatedAt desc
            """)
    List<Mentor> findByVerificationStatusIgnoreCaseOrdered(@Param("status") String status);

    @Query(
            value = """
                    select distinct m from Mentor m
                    left join m.user u
                    left join m.expertise e
                    where (:verificationStatus is null
                           or lower(m.verificationStatus) = lower(cast(:verificationStatus as string)))
                      and (:category is null
                           or lower(e.category) = lower(cast(:category as string)))
                      and (:active is null or (
                            (:active = true and u.accountStatus = com.mentormarketplace.user.model.AccountStatus.ACTIVE)
                            or (:active = false and u.accountStatus <> com.mentormarketplace.user.model.AccountStatus.ACTIVE)
                          ))
                      and (:testStatus is null or m.testStatus = :testStatus)
                      and (:minRating is null or m.rating >= :minRating)
                      and (:maxRating is null or m.rating <= :maxRating)
                      and (
                        :search is null
                        or lower(coalesce(u.firstName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.lastName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.email, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(m.headline, '')) like lower(concat('%', cast(:search as string), '%'))
                        or cast(m.id as string) = cast(:search as string)
                      )
                    """,
            countQuery = """
                    select count(distinct m) from Mentor m
                    left join m.user u
                    left join m.expertise e
                    where (:verificationStatus is null
                           or lower(m.verificationStatus) = lower(cast(:verificationStatus as string)))
                      and (:category is null
                           or lower(e.category) = lower(cast(:category as string)))
                      and (:active is null or (
                            (:active = true and u.accountStatus = com.mentormarketplace.user.model.AccountStatus.ACTIVE)
                            or (:active = false and u.accountStatus <> com.mentormarketplace.user.model.AccountStatus.ACTIVE)
                          ))
                      and (:testStatus is null or m.testStatus = :testStatus)
                      and (:minRating is null or m.rating >= :minRating)
                      and (:maxRating is null or m.rating <= :maxRating)
                      and (
                        :search is null
                        or lower(coalesce(u.firstName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.lastName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.email, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(m.headline, '')) like lower(concat('%', cast(:search as string), '%'))
                        or cast(m.id as string) = cast(:search as string)
                      )
                    """
    )
    Page<Mentor> searchAdmin(
            @Param("search") String search,
            @Param("verificationStatus") String verificationStatus,
            @Param("category") String category,
            @Param("active") Boolean active,
            @Param("testStatus") com.mentormarketplace.mentor.model.MentorTestStatus testStatus,
            @Param("minRating") java.math.BigDecimal minRating,
            @Param("maxRating") java.math.BigDecimal maxRating,
            Pageable pageable
    );

    @Query("""
            select distinct m from Mentor m
            left join fetch m.user
            left join fetch m.expertise
            where m.id = :id
            """)
    Optional<Mentor> findByIdWithUserAndExpertise(@Param("id") UUID id);

    @Query("""
            select m from Mentor m
            left join fetch m.user u
            where (
              lower(coalesce(u.firstName, '')) like lower(concat('%', :q, '%'))
              or lower(coalesce(u.lastName, '')) like lower(concat('%', :q, '%'))
              or lower(coalesce(u.email, '')) like lower(concat('%', :q, '%'))
              or cast(m.id as string) = :q
            )
            """)
    List<Mentor> searchQuick(@Param("q") String q, Pageable pageable);
}
