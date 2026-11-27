package vn.radartygia.user.dto;

import vn.radartygia.user.entity.Role;
import vn.radartygia.user.entity.UserStatus;

/** Optional filters: free text over username / email / full name, role, status. */
public record UserSearchCriteria(String q, Role role, UserStatus status) {
}
