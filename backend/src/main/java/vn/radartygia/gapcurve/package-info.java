/**
 * Đường cong gap lãi suất (USD/VND): a fixed 10-tenor parameter table (gap %/year and swap points in VND, buy and
 * sell), versioned per session. points = spot × gap/100 × days/365 (rounded to whole VND); the user enters gap or
 * points per side and the other is derived. GAP_CURVE_VIEW to read, GAP_CURVE_MANAGE to import / update.
 */
package vn.radartygia.gapcurve;
