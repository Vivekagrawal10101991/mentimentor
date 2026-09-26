package com.mentormarketplace.admin.ops.support;

import com.mentormarketplace.admin.model.PortalAdmin;
import com.mentormarketplace.admin.repository.PortalAdminRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AdminActorResolver {

    private final PortalAdminRepository portalAdminRepository;

    public AdminActorResolver(PortalAdminRepository portalAdminRepository) {
        this.portalAdminRepository = portalAdminRepository;
    }

    public record AdminActor(UUID id, String username) {
    }

    public AdminActor requireActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UUID actorId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        PortalAdmin admin = portalAdminRepository.findById(actorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Admin not found"));
        return new AdminActor(admin.getId(), admin.getUsername());
    }

    public UUID requireActorId() {
        return requireActor().id();
    }
}
