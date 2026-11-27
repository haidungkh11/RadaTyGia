package vn.radartygia.identity.security;

import java.util.ArrayList;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.radartygia.permission.entity.Permission;
import vn.radartygia.permission.service.PermissionService;
import vn.radartygia.user.entity.User;
import vn.radartygia.user.repository.UserRepository;

/**
 * Builds authorities from the database on every request (not from token claims), so locking an account, changing a
 * role or editing the permission matrix takes effect immediately. Authorities: {@code ROLE_<role>} plus one
 * authority per permission code (e.g. {@code USER_VIEW}).
 */
@Component
public class AppJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;
    private final PermissionService permissionService;

    public AppJwtAuthenticationConverter(UserRepository userRepository, PermissionService permissionService) {
        this.userRepository = userRepository;
        this.permissionService = permissionService;
    }

    @Override
    @Transactional(readOnly = true)
    public AbstractAuthenticationToken convert(Jwt jwt) {
        User user = userRepository.findByUsername(jwt.getSubject())
                .filter(User::isActive)
                .orElseThrow(() -> new DisabledException("Account not found or locked"));
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(user.getRole().authority()));
        for (Permission permission : permissionService.permissionsOf(user.getRole())) {
            authorities.add(new SimpleGrantedAuthority(permission.authority()));
        }
        return new JwtAuthenticationToken(jwt, authorities, user.getUsername());
    }
}
