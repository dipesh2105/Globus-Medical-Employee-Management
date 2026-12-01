package com.app.auth;

/** Application roles stored in users.role (constrained by chk_users_role). */
public final class Roles {
    /** Full access: employee CRUD and reports. */
    public static final String ADMIN = "ADMIN";
    /** Read-only access to the employee directory. */
    public static final String USER = "USER";

    private Roles() {
    }
}
