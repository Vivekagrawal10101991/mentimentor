package com.mentormarketplace.parentaccess;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ParentAccountRepository extends JpaRepository<ParentAccount, UUID> {

    Optional<ParentAccount> findByCountryCodeAndPhoneNumber(String countryCode, String phoneNumber);

    @Modifying
    @Query("delete from ParentAccount p where not exists (select 1 from ParentLink l where l.parent = p)")
    void deleteWithoutStudents();
}
