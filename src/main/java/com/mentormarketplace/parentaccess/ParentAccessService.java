package com.mentormarketplace.parentaccess;

import com.mentormarketplace.auth.JwtTokenService;
import com.mentormarketplace.auth.dto.SendOtpResponse;
import com.mentormarketplace.auth.dto.UserSummary;
import com.mentormarketplace.auth.dto.VerifyOtpContractResponse;
import com.mentormarketplace.auth.dto.VerifyOtpRequest;
import com.mentormarketplace.auth.service.OtpAuthService;
import com.mentormarketplace.auth.service.OtpAuthService.VerifiedPhone;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.common.exception.ResourceNotFoundException;
import com.mentormarketplace.config.JwtProperties;
import com.mentormarketplace.progress.PersonName;
import com.mentormarketplace.user.model.User;
import com.mentormarketplace.user.repository.UserRepository;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Links parents to students, signs parents in, and decides which students a parent may see. */
@Service
public class ParentAccessService {

    static final int MAX_PARENTS = 2;
    private static final int CODES_PER_DAY = 5;

    private final ParentAccountRepository parents;
    private final ParentLinkRepository links;
    private final UserRepository users;
    private final OtpAuthService codes;
    private final JwtTokenService tokens;
    private final JwtProperties jwtProperties;
    private final StringRedisTemplate redis;

    public ParentAccessService(
            ParentAccountRepository parents,
            ParentLinkRepository links,
            UserRepository users,
            OtpAuthService codes,
            JwtTokenService tokens,
            JwtProperties jwtProperties,
            StringRedisTemplate redis
    ) {
        this.parents = parents;
        this.links = links;
        this.users = users;
        this.codes = codes;
        this.tokens = tokens;
        this.jwtProperties = jwtProperties;
        this.redis = redis;
    }

    @Transactional(readOnly = true)
    public ParentAccessDtos.Parents parentsOf(UUID studentId) {
        return new ParentAccessDtos.Parents(
                links.findByStudent_IdOrderById(studentId).stream()
                        .map(l -> new ParentAccessDtos.Parent(l.getId(), l.getName(), masked(l.getParent())))
                        .toList(),
                MAX_PARENTS,
                !student(studentId).isMinor());
    }

    public SendOtpResponse sendCode(UUID studentId, String countryCode, String phoneNumber) {
        requireRoom(studentId);
        String key = "parent-link:codes:" + studentId;
        Long sent = redis.opsForValue().increment(key);
        if (sent != null && sent == 1) {
            redis.expire(key, Duration.ofDays(1));
        }
        if (sent == null || sent > CODES_PER_DAY) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "You have asked for too many codes today. Please try again tomorrow.");
        }
        return codes.sendParentLinkOtp(studentId, countryCode, phoneNumber);
    }

    @Transactional
    public ParentAccessDtos.Parents confirm(UUID studentId, String name, VerifyOtpRequest code) {
        requireRoom(studentId);
        VerifiedPhone phone = codes.verifyParentLinkOtp(studentId, code);
        ParentAccount parent = parents.findByCountryCodeAndPhoneNumber(phone.countryCode(), phone.phoneNumber())
                .orElseGet(() -> parents.save(new ParentAccount(phone.countryCode(), phone.phoneNumber())));
        if (links.existsByParent_IdAndStudent_Id(parent.getId(), studentId)) {
            throw new BadRequestException("This number is already added");
        }
        links.save(new ParentLink(student(studentId), parent, name.strip()));
        return parentsOf(studentId);
    }

    @Transactional
    public ParentAccessDtos.Parents remove(UUID studentId, Long linkId) {
        if (student(studentId).isMinor()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Students under 18 can't remove a parent. Please contact support.");
        }
        if (links.deleteOne(linkId, studentId) == 0) {
            throw new ResourceNotFoundException("Parent not found");
        }
        parents.deleteWithoutStudents();
        return parentsOf(studentId);
    }

    /** For account deletion, so no phone number of a parent is left behind. */
    @Transactional
    public void removeAllFor(UUID studentId) {
        links.deleteForStudent(studentId);
        parents.deleteWithoutStudents();
    }

    public VerifyOtpContractResponse signIn(VerifyOtpRequest code) {
        VerifiedPhone phone = codes.verifyPhone(code);
        ParentAccount parent = parents.findByCountryCodeAndPhoneNumber(phone.countryCode(), phone.phoneNumber())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "This number isn't linked to a student yet. Ask your child to add you from their "
                                + "performance page on Mentimentor."));
        return session(parent, tokens.createRefreshToken(parent.getId()));
    }

    public Optional<VerifyOtpContractResponse> refresh(UUID parentId, String refreshToken) {
        return parents.findById(parentId).map(parent -> session(parent, refreshToken));
    }

    @Transactional(readOnly = true)
    public List<ParentAccessDtos.Child> children(UUID parentId) {
        return links.findChildren(parentId).stream()
                .map(l -> new ParentAccessDtos.Child(l.getStudent().getId(),
                        PersonName.of(l.getStudent(), "Student")))
                .toList();
    }

    /** Checked on every request, so removing a parent takes effect at once. */
    public void requireChild(UUID parentId, UUID studentId) {
        if (studentId == null || !links.existsByParent_IdAndStudent_Id(parentId, studentId)) {
            throw new ResourceNotFoundException("Not found");
        }
    }

    private VerifyOtpContractResponse session(ParentAccount parent, String refreshToken) {
        List<String> roles = List.of(ParentAccount.ROLE);
        return new VerifyOtpContractResponse(
                tokens.createAccessToken(parent.getId(), roles),
                refreshToken,
                "Bearer",
                Math.max(60, jwtProperties.accessTokenTtl().toSeconds()),
                new UserSummary(parent.getId(), parent.getPhoneNumber(), roles));
    }

    private void requireRoom(UUID studentId) {
        if (links.findByStudent_IdOrderById(studentId).size() >= MAX_PARENTS) {
            throw new BadRequestException("You can add up to " + MAX_PARENTS + " parents");
        }
    }

    private User student(UUID studentId) {
        return users.findById(studentId).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private static String masked(ParentAccount parent) {
        String number = parent.getPhoneNumber();
        return parent.getCountryCode() + " ••••" + number.substring(number.length() - 4);
    }
}
