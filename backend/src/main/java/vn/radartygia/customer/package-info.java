/**
 * Khách hàng doanh nghiệp và dữ liệu nguồn của họ (spec "Điểm Tựa XNK" section 4): khach_hang, nghia_vu_tttm,
 * nhu_cau_du_kien, khoan_vay, giao_dich, lich_su_fx, chinh_sach. Every read is scoped by branch: head office sees all,
 * RM / LD_CN only customers of their branch (spec 3.4). Customers, obligations and loans have manual entry; the
 * other tables are loaded by the Excel import ({@code dataimport}).
 */
package vn.radartygia.customer;
