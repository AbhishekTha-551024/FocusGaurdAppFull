package com.focusguard.app.domain.repository

/**
 * Read-only view of the cached FocusGuard Pro entitlement for domain use cases.
 * Implemented by the billing data layer; reads are in-memory and safe on any thread.
 */
interface ProEntitlementProvider {
    val isProActive: Boolean
}
