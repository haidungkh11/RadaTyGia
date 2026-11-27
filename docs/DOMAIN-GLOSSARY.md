# Domain glossary

- **Currency pair**: ordered pair `BASE/QUOTE`. `USD/VND = 25,000` means 1 USD corresponds to 25,000 VND.
- **Rate observation**: one rate value published by a source at a specific observation time.
- **Observed time**: time the source says the rate applies to/published it.
- **Ingested time**: time Radar Tỷ Giá received and persisted the observation.
- **Indicative/reference rate**: informational value; not necessarily executable.
- **Bid**: price at which a quoting party buys the base currency (confirm provider convention).
- **Ask/offer**: price at which a quoting party sells the base currency (confirm provider convention).
- **Mid**: midpoint derived from bid and ask; not itself necessarily tradable.
- **Stale rate**: rate older than a product-defined freshness threshold. Threshold must be configured by source/pair/market if needed.
- **Source**: provider or institution that supplied the observation.
- **Giá vốn (cost price)**: internal bank buy / sell price (VND per 1 unit of a foreign currency) entered manually for a data date; one record per currency per date. Not market data from a provider and not an executable quote.
- **Giá ngân hàng mua / bán (bank buy / sell)**: price at which the bank buys / sells 1 unit of the foreign currency, in VND; sell ≥ buy.
- **Ngày dữ liệu (data date)**: the calendar day a cost price applies to (no time of day, no time zone).
- **Gap lãi suất (interest-rate gap)**: annualized difference (%/năm) used to derive forward points for a tenor; separate values for mua (buy) and bán (sell).
- **Điểm (points)**: VND amount for a tenor: spot × gap/100 × days/365, rounded to whole VND.
- **Kỳ hạn (tenor)**: ON, 1W, 2W, 3W, 1M, 2M, 3M, 6M, 9M, 1Y with fixed day counts 1, 7, 14, 21, 30, 61, 91, 182, 273, 365.
- **Phiên (session/version) gap**: one published curve (data date, spot, 10 rows); the latest is the effective table ("bảng đang hiệu lực").
- **bp (basis point)**: 0,01 %/năm; Δ ≥ 30 bp is highlighted.
- **Ingestion**: retrieving, normalizing, validating, and persisting provider data.

Do not infer bid/ask perspective or quote type from field names alone; confirm the provider's documentation.
