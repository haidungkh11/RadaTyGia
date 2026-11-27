package vn.radartygia.permission.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** One granted (role, permission) pair for a configurable role (CN/KH). */
@Entity
@Table(name = "role_permission")
public class RolePermission {

    @EmbeddedId
    private Key id;

    protected RolePermission() {
        // for JPA
    }

    public RolePermission(String role, String permission) {
        this.id = new Key(role, permission);
    }

    public String getRole() {
        return id.role;
    }

    public String getPermission() {
        return id.permission;
    }

    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "role", nullable = false, length = 10)
        private String role;

        @Column(name = "permission", nullable = false, length = 50)
        private String permission;

        protected Key() {
            // for JPA
        }

        public Key(String role, String permission) {
            this.role = role;
            this.permission = permission;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(role, k.role) && Objects.equals(permission, k.permission);
        }

        @Override
        public int hashCode() {
            return Objects.hash(role, permission);
        }
    }
}
