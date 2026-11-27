package vn.radartygia.customer.dto;

import vn.radartygia.user.dto.UserRef;

/** An active RM of a branch, for the "Phụ trách" select. */
public record RmOption(Long id, String username, String fullName) {

    public static RmOption from(UserRef u) {
        return new RmOption(u.id(), u.username(), u.fullName());
    }
}
