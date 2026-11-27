/**
 * Nạp dữ liệu nguồn bằng file Excel (spec 4.3, 15.2): validate the whole workbook first, then apply all-or-nothing.
 * A sheet in the file replaces the table of the same name; sheets absent from the file keep their data. Exception:
 * khach_hang is upserted by CIF (customers are never deleted by an import because manual data references them).
 */
package vn.radartygia.dataimport;
