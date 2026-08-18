package zw.co.clins.entity;

/**
 * Access levels for the system. Spring Security authorities are derived
 * as "ROLE_" + name(), e.g. ROLE_ADMIN.
 */
public enum Role {
    ADMIN,
    MANAGER,
    MECHANIC,
    CUSTOMER
}
