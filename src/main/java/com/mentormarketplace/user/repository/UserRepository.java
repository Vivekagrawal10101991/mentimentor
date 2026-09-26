package com.mentormarketplace.user.repository;

import com.mentormarketplace.common.model.KycStatus;
import com.mentormarketplace.user.model.AccountRole;
import com.mentormarketplace.user.model.AccountStatus;
import com.mentormarketplace.user.model.User;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByCountryCodeAndPhoneNumber(String countryCode, String phoneNumber);

    Optional<User> findByGoogleSub(String googleSub);

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findBySelfKycStatusOrderByCreatedAtAsc(KycStatus selfKycStatus);

    long countByAccountRole(AccountRole accountRole);

    long countByAccountRoleAndAccountStatus(AccountRole accountRole, AccountStatus accountStatus);

    @Query("""
            select count(u) from User u
            where u.accountRole = :role
              and u.createdAt >= :fromTs
              and u.createdAt < :toTs
            """)
    long countByRoleCreatedBetween(
            @Param("role") AccountRole role,
            @Param("fromTs") Instant fromTs,
            @Param("toTs") Instant toTs
    );

    @Query(
            value = """
                    select u from User u
                    where u.accountRole = com.mentormarketplace.user.model.AccountRole.mentee
                      and (:accountStatus is null or u.accountStatus = :accountStatus)
                      and (
                        :search is null
                        or lower(coalesce(u.firstName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.lastName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.email, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.phoneNumber, '')) like lower(concat('%', cast(:search as string), '%'))
                        or cast(u.id as string) = cast(:search as string)
                      )
                    """,
            countQuery = """
                    select count(u) from User u
                    where u.accountRole = com.mentormarketplace.user.model.AccountRole.mentee
                      and (:accountStatus is null or u.accountStatus = :accountStatus)
                      and (
                        :search is null
                        or lower(coalesce(u.firstName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.lastName, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.email, '')) like lower(concat('%', cast(:search as string), '%'))
                        or lower(coalesce(u.phoneNumber, '')) like lower(concat('%', cast(:search as string), '%'))
                        or cast(u.id as string) = cast(:search as string)
                      )
                    """
    )
    Page<User> searchMentees(
            @Param("search") String search,
            @Param("accountStatus") AccountStatus accountStatus,
            Pageable pageable
    );

    @Query("""
            select u from User u
            where u.accountRole = com.mentormarketplace.user.model.AccountRole.mentee
              and (
                lower(coalesce(u.firstName, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(u.lastName, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(u.email, '')) like lower(concat('%', :q, '%'))
                or lower(coalesce(u.phoneNumber, '')) like lower(concat('%', :q, '%'))
                or cast(u.id as string) = :q
              )
            """)
    List<User> searchMenteesQuick(@Param("q") String q, Pageable pageable);
}
