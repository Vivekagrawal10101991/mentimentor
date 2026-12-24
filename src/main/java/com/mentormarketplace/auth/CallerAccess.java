package com.mentormarketplace.auth;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Ownership check for endpoints whose request names the user it acts for. */
public final class CallerAccess {

    private CallerAccess() {}

    /** Rejects with 403 unless {@code ownerUserId} is the signed-in caller. A missing id never matches. */
    public static void requireOwner(UUID ownerUserId, UUID callerUserId) {
        if (ownerUserId == null || !ownerUserId.equals(callerUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this resource");
        }
    }
}
