package vn.radartygia.customer.dto;

/** Free text over CIF / name, optional branch (head office only; branch users are always scoped). */
public record CustomerSearchCriteria(String q, Long branchId) {
}
