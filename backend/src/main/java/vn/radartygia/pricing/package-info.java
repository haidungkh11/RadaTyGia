/**
 * Định giá kỳ hạn (spec "Điểm Tựa XNK" sections 6–9). {@code pricing.domain} holds pure, framework-free calculation
 * code (BigDecimal only): business-day calendar and spot date, gap interpolation, forward cost / quote, obligation and
 * hedge-policy amounts, comparison with the issue-date rate S₀, NIM room / level and scenarios. Persistence-backed
 * services and the pricing desk API build on it in later phases.
 */
package vn.radartygia.pricing;
