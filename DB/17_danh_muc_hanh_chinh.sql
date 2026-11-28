/* =========================================================================
   Migration 17 — DANH MUC HANH CHINH DAY DU (63 tinh, 696 quan/huyen)

   Van de duoc sua:
     Bang provinces chi co 2 dong va districts co 6 dong, nen hai o chon
     "Tinh / Thanh pho" va "Quan / Huyen" o man ho so gan nhu trong. Khong the
     nhap dia chi cho nguoi benh hay nhan vien o bat ky dau ngoai Ha Noi va
     TP Ho Chi Minh.

   CACH CHAY — DOC KY:
     Tep nay chua tieng Viet CO DAU, nen BAT BUOC chay voi tham so -f 65001:

         sqlcmd -S localhost -E -d HomeCareDB -f 65001 -i 17_danh_muc_hanh_chinh.sql

     Thieu -f 65001 thi sqlcmd doc tep theo bang ma he thong va du lieu vao co
     so du lieu bi hong AM THAM: cau lenh van chay xong, van bao thanh cong,
     chi co chu la sai. Da do thu: chu "Quan" (co dau) luu khong dung tham so
     thi thanh 6 ky tu voi ma 225, thay vi 4 ky tu voi ma 7853.
     Day cung la ly do du lieu mau ban dau dat ten khong dau.

   KHONG co cau USE: chay vao dung co so du lieu truyen bang -d. Viet cung ten
   co so du lieu tung lam migration 05 bo sot mot cau lenh khi dung ban kiem
   thu, nen o day khong lap lai cach do.

   An toan du lieu:
     - Chi THEM dong moi va DOI TEN sau dong cu cho dung chinh ta.
     - Khong xoa dong nao, khong doi province_id hay district_id, nen moi tham
       chieu tu users va patients van nguyen ven.
     - Chay lai nhieu lan cho cung ket qua.
   ========================================================================= */

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

SET NOCOUNT ON;
GO

/* --- 1. Dua 2 tinh va 6 quan san co ve dung ten chinh thuc ---------------
   Giu nguyen id vi users.district_id va patients.district_id dang tro toi. */
/* Nhan MOI cach viet cu cua hai tinh nay. Seed da qua ba doi ten:
   khong dau, roi co dau dang ngan, roi ten chinh thuc. Chi nhan mot
   dang thi co so du lieu dung dang kia se khong duoc doi ten, va buoc
   nap danh muc ben duoi se chen them mot dong trung. */
UPDATE provinces SET province_name = N'Thành phố Hồ Chí Minh'
 WHERE province_name IN (N'TP. Ho Chi Minh', N'TP. Hồ Chí Minh',
                         N'Hồ Chí Minh');
UPDATE provinces SET province_name = N'Thành phố Hà Nội'
 WHERE province_name IN (N'Ha Noi', N'Hà Nội');

UPDATE districts SET district_name = N'Quận 1'            WHERE district_name = N'Quan 1';
UPDATE districts SET district_name = N'Quận 3'            WHERE district_name = N'Quan 3';
UPDATE districts SET district_name = N'Quận Bình Thạnh'   WHERE district_name = N'Quan Binh Thanh';
UPDATE districts SET district_name = N'Quận Gò Vấp'       WHERE district_name = N'Quan Go Vap';
UPDATE districts SET district_name = N'Quận Ba Đình'      WHERE district_name = N'Quan Ba Dinh';
UPDATE districts SET district_name = N'Quận Cầu Giấy'     WHERE district_name = N'Quan Cau Giay';
GO

/* --- 2. Them cac tinh con thieu ---------------------------------------- */
INSERT INTO provinces (province_name)
SELECT v.ten
  FROM (VALUES
          (N'Thành phố Cần Thơ'),
          (N'Thành phố Huế'),
          (N'Thành phố Hà Nội'),
          (N'Thành phố Hải Phòng'),
          (N'Thành phố Hồ Chí Minh'),
          (N'Thành phố Đà Nẵng'),
          (N'Tỉnh An Giang'),
          (N'Tỉnh Bà Rịa - Vũng Tàu'),
          (N'Tỉnh Bình Dương'),
          (N'Tỉnh Bình Phước'),
          (N'Tỉnh Bình Thuận'),
          (N'Tỉnh Bình Định'),
          (N'Tỉnh Bạc Liêu'),
          (N'Tỉnh Bắc Giang'),
          (N'Tỉnh Bắc Kạn'),
          (N'Tỉnh Bắc Ninh'),
          (N'Tỉnh Bến Tre'),
          (N'Tỉnh Cao Bằng'),
          (N'Tỉnh Cà Mau'),
          (N'Tỉnh Gia Lai'),
          (N'Tỉnh Hoà Bình'),
          (N'Tỉnh Hà Giang'),
          (N'Tỉnh Hà Nam'),
          (N'Tỉnh Hà Tĩnh'),
          (N'Tỉnh Hưng Yên'),
          (N'Tỉnh Hải Dương'),
          (N'Tỉnh Hậu Giang'),
          (N'Tỉnh Khánh Hòa'),
          (N'Tỉnh Kiên Giang'),
          (N'Tỉnh Kon Tum'),
          (N'Tỉnh Lai Châu'),
          (N'Tỉnh Long An'),
          (N'Tỉnh Lào Cai'),
          (N'Tỉnh Lâm Đồng'),
          (N'Tỉnh Lạng Sơn'),
          (N'Tỉnh Nam Định'),
          (N'Tỉnh Nghệ An'),
          (N'Tỉnh Ninh Bình'),
          (N'Tỉnh Ninh Thuận'),
          (N'Tỉnh Phú Thọ'),
          (N'Tỉnh Phú Yên'),
          (N'Tỉnh Quảng Bình'),
          (N'Tỉnh Quảng Nam'),
          (N'Tỉnh Quảng Ngãi'),
          (N'Tỉnh Quảng Ninh'),
          (N'Tỉnh Quảng Trị'),
          (N'Tỉnh Sóc Trăng'),
          (N'Tỉnh Sơn La'),
          (N'Tỉnh Thanh Hóa'),
          (N'Tỉnh Thái Bình'),
          (N'Tỉnh Thái Nguyên'),
          (N'Tỉnh Tiền Giang'),
          (N'Tỉnh Trà Vinh'),
          (N'Tỉnh Tuyên Quang'),
          (N'Tỉnh Tây Ninh'),
          (N'Tỉnh Vĩnh Long'),
          (N'Tỉnh Vĩnh Phúc'),
          (N'Tỉnh Yên Bái'),
          (N'Tỉnh Điện Biên'),
          (N'Tỉnh Đắk Lắk'),
          (N'Tỉnh Đắk Nông'),
          (N'Tỉnh Đồng Nai'),
          (N'Tỉnh Đồng Tháp')
       ) AS v(ten)
 WHERE NOT EXISTS (SELECT 1 FROM provinces p WHERE p.province_name = v.ten);
GO

/* --- 3. Them cac quan/huyen con thieu, moi tinh mot cau lenh ------------ */

/* Thành phố Cần Thơ — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cờ Đỏ'),
          (N'Huyện Phong Điền'),
          (N'Huyện Thới Lai'),
          (N'Huyện Vĩnh Thạnh'),
          (N'Quận Bình Thuỷ'),
          (N'Quận Cái Răng'),
          (N'Quận Ninh Kiều'),
          (N'Quận Thốt Nốt'),
          (N'Quận Ô Môn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Cần Thơ'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Huế — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện A Lưới'),
          (N'Huyện Phú Lộc'),
          (N'Huyện Phú Vang'),
          (N'Huyện Quảng Điền'),
          (N'Quận Phú Xuân'),
          (N'Quận Thuận Hóa'),
          (N'Thị xã Hương Thủy'),
          (N'Thị xã Hương Trà'),
          (N'Thị xã Phong Điền')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Huế'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Hà Nội — 30 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Vì'),
          (N'Huyện Chương Mỹ'),
          (N'Huyện Gia Lâm'),
          (N'Huyện Hoài Đức'),
          (N'Huyện Mê Linh'),
          (N'Huyện Mỹ Đức'),
          (N'Huyện Phú Xuyên'),
          (N'Huyện Phúc Thọ'),
          (N'Huyện Quốc Oai'),
          (N'Huyện Sóc Sơn'),
          (N'Huyện Thanh Oai'),
          (N'Huyện Thanh Trì'),
          (N'Huyện Thường Tín'),
          (N'Huyện Thạch Thất'),
          (N'Huyện Đan Phượng'),
          (N'Huyện Đông Anh'),
          (N'Huyện Ứng Hòa'),
          (N'Quận Ba Đình'),
          (N'Quận Bắc Từ Liêm'),
          (N'Quận Cầu Giấy'),
          (N'Quận Hai Bà Trưng'),
          (N'Quận Hoàn Kiếm'),
          (N'Quận Hoàng Mai'),
          (N'Quận Hà Đông'),
          (N'Quận Long Biên'),
          (N'Quận Nam Từ Liêm'),
          (N'Quận Thanh Xuân'),
          (N'Quận Tây Hồ'),
          (N'Quận Đống Đa'),
          (N'Thị xã Sơn Tây')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Hà Nội'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Hải Phòng — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Lão'),
          (N'Huyện Bạch Long Vĩ'),
          (N'Huyện Cát Hải'),
          (N'Huyện Kiến Thuỵ'),
          (N'Huyện Tiên Lãng'),
          (N'Huyện Vĩnh Bảo'),
          (N'Quận An Dương'),
          (N'Quận Dương Kinh'),
          (N'Quận Hải An'),
          (N'Quận Hồng Bàng'),
          (N'Quận Kiến An'),
          (N'Quận Lê Chân'),
          (N'Quận Ngô Quyền'),
          (N'Quận Đồ Sơn'),
          (N'Thành phố Thuỷ Nguyên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Hải Phòng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Hồ Chí Minh — 22 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Chánh'),
          (N'Huyện Cần Giờ'),
          (N'Huyện Củ Chi'),
          (N'Huyện Hóc Môn'),
          (N'Huyện Nhà Bè'),
          (N'Quận 1'),
          (N'Quận 10'),
          (N'Quận 11'),
          (N'Quận 12'),
          (N'Quận 3'),
          (N'Quận 4'),
          (N'Quận 5'),
          (N'Quận 6'),
          (N'Quận 7'),
          (N'Quận 8'),
          (N'Quận Bình Thạnh'),
          (N'Quận Bình Tân'),
          (N'Quận Gò Vấp'),
          (N'Quận Phú Nhuận'),
          (N'Quận Tân Bình'),
          (N'Quận Tân Phú'),
          (N'Thành phố Thủ Đức')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Hồ Chí Minh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Thành phố Đà Nẵng — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hoàng Sa'),
          (N'Huyện Hòa Vang'),
          (N'Quận Cẩm Lệ'),
          (N'Quận Hải Châu'),
          (N'Quận Liên Chiểu'),
          (N'Quận Ngũ Hành Sơn'),
          (N'Quận Sơn Trà'),
          (N'Quận Thanh Khê')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Thành phố Đà Nẵng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh An Giang — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Phú'),
          (N'Huyện Châu Phú'),
          (N'Huyện Châu Thành'),
          (N'Huyện Chợ Mới'),
          (N'Huyện Phú Tân'),
          (N'Huyện Thoại Sơn'),
          (N'Huyện Tri Tôn'),
          (N'Thành phố Châu Đốc'),
          (N'Thành phố Long Xuyên'),
          (N'Thị xã Tân Châu'),
          (N'Thị xã Tịnh Biên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh An Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bà Rịa - Vũng Tàu — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Đức'),
          (N'Huyện Côn Đảo'),
          (N'Huyện Long Đất'),
          (N'Huyện Xuyên Mộc'),
          (N'Thành phố Bà Rịa'),
          (N'Thành phố Vũng Tàu'),
          (N'Thị xã Phú Mỹ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bà Rịa - Vũng Tàu'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Dương — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bàu Bàng'),
          (N'Huyện Bắc Tân Uyên'),
          (N'Huyện Dầu Tiếng'),
          (N'Huyện Phú Giáo'),
          (N'Thành phố Bến Cát'),
          (N'Thành phố Dĩ An'),
          (N'Thành phố Thuận An'),
          (N'Thành phố Thủ Dầu Một'),
          (N'Thành phố Tân Uyên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Dương'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Phước — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bù Gia Mập'),
          (N'Huyện Bù Đăng'),
          (N'Huyện Bù Đốp'),
          (N'Huyện Hớn Quản'),
          (N'Huyện Lộc Ninh'),
          (N'Huyện Phú Riềng'),
          (N'Huyện Đồng Phú'),
          (N'Thành phố Đồng Xoài'),
          (N'Thị xã Bình Long'),
          (N'Thị xã Chơn Thành'),
          (N'Thị xã Phước Long')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Phước'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Thuận — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Bình'),
          (N'Huyện Hàm Thuận Bắc'),
          (N'Huyện Hàm Thuận Nam'),
          (N'Huyện Hàm Tân'),
          (N'Huyện Phú Quí'),
          (N'Huyện Tuy Phong'),
          (N'Huyện Tánh Linh'),
          (N'Huyện Đức Linh'),
          (N'Thành phố Phan Thiết'),
          (N'Thị xã La Gi')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Thuận'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bình Định — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Lão'),
          (N'Huyện Hoài Ân'),
          (N'Huyện Phù Cát'),
          (N'Huyện Phù Mỹ'),
          (N'Huyện Tuy Phước'),
          (N'Huyện Tây Sơn'),
          (N'Huyện Vân Canh'),
          (N'Huyện Vĩnh Thạnh'),
          (N'Thành phố Quy Nhơn'),
          (N'Thị xã An Nhơn'),
          (N'Thị xã Hoài Nhơn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bình Định'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bạc Liêu — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hoà Bình'),
          (N'Huyện Hồng Dân'),
          (N'Huyện Phước Long'),
          (N'Huyện Vĩnh Lợi'),
          (N'Huyện Đông Hải'),
          (N'Thành phố Bạc Liêu'),
          (N'Thị xã Giá Rai')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bạc Liêu'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bắc Giang — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hiệp Hòa'),
          (N'Huyện Lạng Giang'),
          (N'Huyện Lục Nam'),
          (N'Huyện Lục Ngạn'),
          (N'Huyện Sơn Động'),
          (N'Huyện Tân Yên'),
          (N'Huyện Yên Thế'),
          (N'Thành phố Bắc Giang'),
          (N'Thị xã Chũ'),
          (N'Thị xã Việt Yên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bắc Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bắc Kạn — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Bể'),
          (N'Huyện Bạch Thông'),
          (N'Huyện Chợ Mới'),
          (N'Huyện Chợ Đồn'),
          (N'Huyện Na Rì'),
          (N'Huyện Ngân Sơn'),
          (N'Huyện Pác Nặm'),
          (N'Thành Phố Bắc Kạn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bắc Kạn'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bắc Ninh — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Gia Bình'),
          (N'Huyện Lương Tài'),
          (N'Huyện Tiên Du'),
          (N'Huyện Yên Phong'),
          (N'Thành phố Bắc Ninh'),
          (N'Thành phố Từ Sơn'),
          (N'Thị xã Quế Võ'),
          (N'Thị xã Thuận Thành')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bắc Ninh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Bến Tre — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Tri'),
          (N'Huyện Bình Đại'),
          (N'Huyện Châu Thành'),
          (N'Huyện Chợ Lách'),
          (N'Huyện Giồng Trôm'),
          (N'Huyện Mỏ Cày Bắc'),
          (N'Huyện Mỏ Cày Nam'),
          (N'Huyện Thạnh Phú'),
          (N'Thành phố Bến Tre')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Bến Tre'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Cao Bằng — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bảo Lâm'),
          (N'Huyện Bảo Lạc'),
          (N'Huyện Hoà An'),
          (N'Huyện Hà Quảng'),
          (N'Huyện Hạ Lang'),
          (N'Huyện Nguyên Bình'),
          (N'Huyện Quảng Hòa'),
          (N'Huyện Thạch An'),
          (N'Huyện Trùng Khánh'),
          (N'Thành phố Cao Bằng')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Cao Bằng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Cà Mau — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cái Nước'),
          (N'Huyện Ngọc Hiển'),
          (N'Huyện Năm Căn'),
          (N'Huyện Phú Tân'),
          (N'Huyện Thới Bình'),
          (N'Huyện Trần Văn Thời'),
          (N'Huyện U Minh'),
          (N'Huyện Đầm Dơi'),
          (N'Thành phố Cà Mau')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Cà Mau'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Gia Lai — 17 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Chư Prông'),
          (N'Huyện Chư Păh'),
          (N'Huyện Chư Pưh'),
          (N'Huyện Chư Sê'),
          (N'Huyện Ia Grai'),
          (N'Huyện Ia Pa'),
          (N'Huyện KBang'),
          (N'Huyện Krông Pa'),
          (N'Huyện Kông Chro'),
          (N'Huyện Mang Yang'),
          (N'Huyện Phú Thiện'),
          (N'Huyện Đăk Pơ'),
          (N'Huyện Đăk Đoa'),
          (N'Huyện Đức Cơ'),
          (N'Thành phố Pleiku'),
          (N'Thị xã An Khê'),
          (N'Thị xã Ayun Pa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Gia Lai'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hoà Bình — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cao Phong'),
          (N'Huyện Kim Bôi'),
          (N'Huyện Lương Sơn'),
          (N'Huyện Lạc Sơn'),
          (N'Huyện Lạc Thủy'),
          (N'Huyện Mai Châu'),
          (N'Huyện Tân Lạc'),
          (N'Huyện Yên Thủy'),
          (N'Huyện Đà Bắc'),
          (N'Thành phố Hòa Bình')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hoà Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hà Giang — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Mê'),
          (N'Huyện Bắc Quang'),
          (N'Huyện Hoàng Su Phì'),
          (N'Huyện Mèo Vạc'),
          (N'Huyện Quang Bình'),
          (N'Huyện Quản Bạ'),
          (N'Huyện Vị Xuyên'),
          (N'Huyện Xín Mần'),
          (N'Huyện Yên Minh'),
          (N'Huyện Đồng Văn'),
          (N'Thành phố Hà Giang')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hà Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hà Nam — 6 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Lục'),
          (N'Huyện Lý Nhân'),
          (N'Huyện Thanh Liêm'),
          (N'Thành phố Phủ Lý'),
          (N'Thị xã Duy Tiên'),
          (N'Thị xã Kim Bảng')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hà Nam'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hà Tĩnh — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Can Lộc'),
          (N'Huyện Cẩm Xuyên'),
          (N'Huyện Hương Khê'),
          (N'Huyện Hương Sơn'),
          (N'Huyện Kỳ Anh'),
          (N'Huyện Nghi Xuân'),
          (N'Huyện Thạch Hà'),
          (N'Huyện Vũ Quang'),
          (N'Huyện Đức Thọ'),
          (N'Thành phố Hà Tĩnh'),
          (N'Thị xã Hồng Lĩnh'),
          (N'Thị xã Kỳ Anh')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hà Tĩnh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hưng Yên — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Khoái Châu'),
          (N'Huyện Kim Động'),
          (N'Huyện Phù Cừ'),
          (N'Huyện Tiên Lữ'),
          (N'Huyện Văn Giang'),
          (N'Huyện Văn Lâm'),
          (N'Huyện Yên Mỹ'),
          (N'Huyện Ân Thi'),
          (N'Thành phố Hưng Yên'),
          (N'Thị xã Mỹ Hào')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hưng Yên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hải Dương — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Giang'),
          (N'Huyện Cẩm Giàng'),
          (N'Huyện Gia Lộc'),
          (N'Huyện Kim Thành'),
          (N'Huyện Nam Sách'),
          (N'Huyện Ninh Giang'),
          (N'Huyện Thanh Hà'),
          (N'Huyện Thanh Miện'),
          (N'Huyện Tứ Kỳ'),
          (N'Thành phố Chí Linh'),
          (N'Thành phố Hải Dương'),
          (N'Thị xã Kinh Môn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hải Dương'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Hậu Giang — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Thành'),
          (N'Huyện Châu Thành A'),
          (N'Huyện Long Mỹ'),
          (N'Huyện Phụng Hiệp'),
          (N'Huyện Vị Thuỷ'),
          (N'Thành phố Ngã Bảy'),
          (N'Thành phố Vị Thanh'),
          (N'Thị xã Long Mỹ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Hậu Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Khánh Hòa — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cam Lâm'),
          (N'Huyện Diên Khánh'),
          (N'Huyện Khánh Sơn'),
          (N'Huyện Khánh Vĩnh'),
          (N'Huyện Trường Sa'),
          (N'Huyện Vạn Ninh'),
          (N'Thành phố Cam Ranh'),
          (N'Thành phố Nha Trang'),
          (N'Thị xã Ninh Hòa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Khánh Hòa'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Kiên Giang — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện An Biên'),
          (N'Huyện An Minh'),
          (N'Huyện Châu Thành'),
          (N'Huyện Giang Thành'),
          (N'Huyện Giồng Riềng'),
          (N'Huyện Gò Quao'),
          (N'Huyện Hòn Đất'),
          (N'Huyện Kiên Hải'),
          (N'Huyện Kiên Lương'),
          (N'Huyện Tân Hiệp'),
          (N'Huyện U Minh Thượng'),
          (N'Huyện Vĩnh Thuận'),
          (N'Thành phố Hà Tiên'),
          (N'Thành phố Phú Quốc'),
          (N'Thành phố Rạch Giá')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Kiên Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Kon Tum — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ia H'' Drai'),
          (N'Huyện Kon Plông'),
          (N'Huyện Kon Rẫy'),
          (N'Huyện Ngọc Hồi'),
          (N'Huyện Sa Thầy'),
          (N'Huyện Tu Mơ Rông'),
          (N'Huyện Đắk Glei'),
          (N'Huyện Đắk Hà'),
          (N'Huyện Đắk Tô'),
          (N'Thành phố Kon Tum')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Kon Tum'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lai Châu — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Mường Tè'),
          (N'Huyện Nậm Nhùn'),
          (N'Huyện Phong Thổ'),
          (N'Huyện Sìn Hồ'),
          (N'Huyện Tam Đường'),
          (N'Huyện Than Uyên'),
          (N'Huyện Tân Uyên'),
          (N'Thành phố Lai Châu')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lai Châu'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Long An — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bến Lức'),
          (N'Huyện Châu Thành'),
          (N'Huyện Cần Giuộc'),
          (N'Huyện Cần Đước'),
          (N'Huyện Mộc Hóa'),
          (N'Huyện Thạnh Hóa'),
          (N'Huyện Thủ Thừa'),
          (N'Huyện Tân Hưng'),
          (N'Huyện Tân Thạnh'),
          (N'Huyện Tân Trụ'),
          (N'Huyện Vĩnh Hưng'),
          (N'Huyện Đức Huệ'),
          (N'Huyện Đức Hòa'),
          (N'Thành phố Tân An'),
          (N'Thị xã Kiến Tường')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Long An'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lào Cai — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bát Xát'),
          (N'Huyện Bảo Thắng'),
          (N'Huyện Bảo Yên'),
          (N'Huyện Bắc Hà'),
          (N'Huyện Mường Khương'),
          (N'Huyện Si Ma Cai'),
          (N'Huyện Văn Bàn'),
          (N'Thành phố Lào Cai'),
          (N'Thị xã Sa Pa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lào Cai'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lâm Đồng — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bảo Lâm'),
          (N'Huyện Di Linh'),
          (N'Huyện Lâm Hà'),
          (N'Huyện Lạc Dương'),
          (N'Huyện Đam Rông'),
          (N'Huyện Đơn Dương'),
          (N'Huyện Đạ Huoai'),
          (N'Huyện Đức Trọng'),
          (N'Thành phố Bảo Lộc'),
          (N'Thành phố Đà Lạt')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lâm Đồng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Lạng Sơn — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Gia'),
          (N'Huyện Bắc Sơn'),
          (N'Huyện Cao Lộc'),
          (N'Huyện Chi Lăng'),
          (N'Huyện Hữu Lũng'),
          (N'Huyện Lộc Bình'),
          (N'Huyện Tràng Định'),
          (N'Huyện Văn Lãng'),
          (N'Huyện Văn Quan'),
          (N'Huyện Đình Lập'),
          (N'Thành phố Lạng Sơn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Lạng Sơn'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Nam Định — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Giao Thủy'),
          (N'Huyện Hải Hậu'),
          (N'Huyện Nam Trực'),
          (N'Huyện Nghĩa Hưng'),
          (N'Huyện Trực Ninh'),
          (N'Huyện Vụ Bản'),
          (N'Huyện Xuân Trường'),
          (N'Huyện Ý Yên'),
          (N'Thành phố Nam Định')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Nam Định'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Nghệ An — 20 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Anh Sơn'),
          (N'Huyện Con Cuông'),
          (N'Huyện Diễn Châu'),
          (N'Huyện Hưng Nguyên'),
          (N'Huyện Kỳ Sơn'),
          (N'Huyện Nam Đàn'),
          (N'Huyện Nghi Lộc'),
          (N'Huyện Nghĩa Đàn'),
          (N'Huyện Quế Phong'),
          (N'Huyện Quỳ Châu'),
          (N'Huyện Quỳ Hợp'),
          (N'Huyện Quỳnh Lưu'),
          (N'Huyện Thanh Chương'),
          (N'Huyện Tân Kỳ'),
          (N'Huyện Tương Dương'),
          (N'Huyện Yên Thành'),
          (N'Huyện Đô Lương'),
          (N'Thành phố Vinh'),
          (N'Thị xã Hoàng Mai'),
          (N'Thị xã Thái Hoà')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Nghệ An'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Ninh Bình — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Gia Viễn'),
          (N'Huyện Kim Sơn'),
          (N'Huyện Nho Quan'),
          (N'Huyện Yên Khánh'),
          (N'Huyện Yên Mô'),
          (N'Thành phố Hoa Lư'),
          (N'Thành phố Tam Điệp')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Ninh Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Ninh Thuận — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bác Ái'),
          (N'Huyện Ninh Hải'),
          (N'Huyện Ninh Phước'),
          (N'Huyện Ninh Sơn'),
          (N'Huyện Thuận Bắc'),
          (N'Huyện Thuận Nam'),
          (N'Thành phố Phan Rang - Tháp Chàm')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Ninh Thuận'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Phú Thọ — 13 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cẩm Khê'),
          (N'Huyện Hạ Hoà'),
          (N'Huyện Lâm Thao'),
          (N'Huyện Phù Ninh'),
          (N'Huyện Tam Nông'),
          (N'Huyện Thanh Ba'),
          (N'Huyện Thanh Sơn'),
          (N'Huyện Thanh Thuỷ'),
          (N'Huyện Tân Sơn'),
          (N'Huyện Yên Lập'),
          (N'Huyện Đoan Hùng'),
          (N'Thành phố Việt Trì'),
          (N'Thị xã Phú Thọ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Phú Thọ'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Phú Yên — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Phú Hoà'),
          (N'Huyện Sông Hinh'),
          (N'Huyện Sơn Hòa'),
          (N'Huyện Tuy An'),
          (N'Huyện Tây Hoà'),
          (N'Huyện Đồng Xuân'),
          (N'Thành phố Tuy Hoà'),
          (N'Thị xã Sông Cầu'),
          (N'Thị xã Đông Hòa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Phú Yên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Bình — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bố Trạch'),
          (N'Huyện Lệ Thủy'),
          (N'Huyện Minh Hóa'),
          (N'Huyện Quảng Ninh'),
          (N'Huyện Quảng Trạch'),
          (N'Huyện Tuyên Hóa'),
          (N'Thành Phố Đồng Hới'),
          (N'Thị xã Ba Đồn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Nam — 17 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Trà My'),
          (N'Huyện Duy Xuyên'),
          (N'Huyện Hiệp Đức'),
          (N'Huyện Nam Giang'),
          (N'Huyện Nam Trà My'),
          (N'Huyện Núi Thành'),
          (N'Huyện Phú Ninh'),
          (N'Huyện Phước Sơn'),
          (N'Huyện Quế Sơn'),
          (N'Huyện Thăng Bình'),
          (N'Huyện Tiên Phước'),
          (N'Huyện Tây Giang'),
          (N'Huyện Đông Giang'),
          (N'Huyện Đại Lộc'),
          (N'Thành phố Hội An'),
          (N'Thành phố Tam Kỳ'),
          (N'Thị xã Điện Bàn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Nam'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Ngãi — 13 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Tơ'),
          (N'Huyện Bình Sơn'),
          (N'Huyện Lý Sơn'),
          (N'Huyện Minh Long'),
          (N'Huyện Mộ Đức'),
          (N'Huyện Nghĩa Hành'),
          (N'Huyện Sơn Hà'),
          (N'Huyện Sơn Tây'),
          (N'Huyện Sơn Tịnh'),
          (N'Huyện Trà Bồng'),
          (N'Huyện Tư Nghĩa'),
          (N'Thành phố Quảng Ngãi'),
          (N'Thị xã Đức Phổ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Ngãi'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Ninh — 13 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Ba Chẽ'),
          (N'Huyện Bình Liêu'),
          (N'Huyện Cô Tô'),
          (N'Huyện Hải Hà'),
          (N'Huyện Tiên Yên'),
          (N'Huyện Vân Đồn'),
          (N'Huyện Đầm Hà'),
          (N'Thành phố Cẩm Phả'),
          (N'Thành phố Hạ Long'),
          (N'Thành phố Móng Cái'),
          (N'Thành phố Uông Bí'),
          (N'Thành phố Đông Triều'),
          (N'Thị xã Quảng Yên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Ninh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Quảng Trị — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cam Lộ'),
          (N'Huyện Cồn Cỏ'),
          (N'Huyện Gio Linh'),
          (N'Huyện Hướng Hóa'),
          (N'Huyện Hải Lăng'),
          (N'Huyện Triệu Phong'),
          (N'Huyện Vĩnh Linh'),
          (N'Huyện Đa Krông'),
          (N'Thành phố Đông Hà'),
          (N'Thị xã Quảng Trị')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Quảng Trị'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Sóc Trăng — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Thành'),
          (N'Huyện Cù Lao Dung'),
          (N'Huyện Kế Sách'),
          (N'Huyện Long Phú'),
          (N'Huyện Mỹ Tú'),
          (N'Huyện Mỹ Xuyên'),
          (N'Huyện Thạnh Trị'),
          (N'Huyện Trần Đề'),
          (N'Thành phố Sóc Trăng'),
          (N'Thị xã Ngã Năm'),
          (N'Thị xã Vĩnh Châu')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Sóc Trăng'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Sơn La — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bắc Yên'),
          (N'Huyện Mai Sơn'),
          (N'Huyện Mường La'),
          (N'Huyện Mộc Châu'),
          (N'Huyện Phù Yên'),
          (N'Huyện Quỳnh Nhai'),
          (N'Huyện Sông Mã'),
          (N'Huyện Sốp Cộp'),
          (N'Huyện Thuận Châu'),
          (N'Huyện Vân Hồ'),
          (N'Huyện Yên Châu'),
          (N'Thành phố Sơn La')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Sơn La'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Thanh Hóa — 26 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bá Thước'),
          (N'Huyện Cẩm Thủy'),
          (N'Huyện Hoằng Hóa'),
          (N'Huyện Hà Trung'),
          (N'Huyện Hậu Lộc'),
          (N'Huyện Lang Chánh'),
          (N'Huyện Mường Lát'),
          (N'Huyện Nga Sơn'),
          (N'Huyện Ngọc Lặc'),
          (N'Huyện Như Thanh'),
          (N'Huyện Như Xuân'),
          (N'Huyện Nông Cống'),
          (N'Huyện Quan Hóa'),
          (N'Huyện Quan Sơn'),
          (N'Huyện Quảng Xương'),
          (N'Huyện Thiệu Hóa'),
          (N'Huyện Thường Xuân'),
          (N'Huyện Thạch Thành'),
          (N'Huyện Thọ Xuân'),
          (N'Huyện Triệu Sơn'),
          (N'Huyện Vĩnh Lộc'),
          (N'Huyện Yên Định'),
          (N'Thành phố Sầm Sơn'),
          (N'Thành phố Thanh Hóa'),
          (N'Thị xã Bỉm Sơn'),
          (N'Thị xã Nghi Sơn')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Thanh Hóa'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Thái Bình — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Hưng Hà'),
          (N'Huyện Kiến Xương'),
          (N'Huyện Quỳnh Phụ'),
          (N'Huyện Thái Thụy'),
          (N'Huyện Tiền Hải'),
          (N'Huyện Vũ Thư'),
          (N'Huyện Đông Hưng'),
          (N'Thành phố Thái Bình')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Thái Bình'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Thái Nguyên — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Phú Bình'),
          (N'Huyện Phú Lương'),
          (N'Huyện Võ Nhai'),
          (N'Huyện Đại Từ'),
          (N'Huyện Định Hóa'),
          (N'Huyện Đồng Hỷ'),
          (N'Thành phố Phổ Yên'),
          (N'Thành phố Sông Công'),
          (N'Thành phố Thái Nguyên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Thái Nguyên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Tiền Giang — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cai Lậy'),
          (N'Huyện Châu Thành'),
          (N'Huyện Chợ Gạo'),
          (N'Huyện Cái Bè'),
          (N'Huyện Gò Công Tây'),
          (N'Huyện Gò Công Đông'),
          (N'Huyện Tân Phú Đông'),
          (N'Huyện Tân Phước'),
          (N'Thành phố Gò Công'),
          (N'Thành phố Mỹ Tho'),
          (N'Thị xã Cai Lậy')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Tiền Giang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Trà Vinh — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Châu Thành'),
          (N'Huyện Càng Long'),
          (N'Huyện Cầu Kè'),
          (N'Huyện Cầu Ngang'),
          (N'Huyện Duyên Hải'),
          (N'Huyện Tiểu Cần'),
          (N'Huyện Trà Cú'),
          (N'Thành phố Trà Vinh'),
          (N'Thị xã Duyên Hải')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Trà Vinh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Tuyên Quang — 7 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Chiêm Hóa'),
          (N'Huyện Hàm Yên'),
          (N'Huyện Lâm Bình'),
          (N'Huyện Na Hang'),
          (N'Huyện Sơn Dương'),
          (N'Huyện Yên Sơn'),
          (N'Thành phố Tuyên Quang')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Tuyên Quang'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Tây Ninh — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bến Cầu'),
          (N'Huyện Châu Thành'),
          (N'Huyện Dương Minh Châu'),
          (N'Huyện Gò Dầu'),
          (N'Huyện Tân Biên'),
          (N'Huyện Tân Châu'),
          (N'Thành phố Tây Ninh'),
          (N'Thị xã Hòa Thành'),
          (N'Thị xã Trảng Bàng')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Tây Ninh'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Vĩnh Long — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Tân'),
          (N'Huyện Long Hồ'),
          (N'Huyện Mang Thít'),
          (N'Huyện Tam Bình'),
          (N'Huyện Trà Ôn'),
          (N'Huyện Vũng Liêm'),
          (N'Thành phố Vĩnh Long'),
          (N'Thị xã Bình Minh')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Vĩnh Long'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Vĩnh Phúc — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Bình Xuyên'),
          (N'Huyện Lập Thạch'),
          (N'Huyện Sông Lô'),
          (N'Huyện Tam Dương'),
          (N'Huyện Tam Đảo'),
          (N'Huyện Vĩnh Tường'),
          (N'Huyện Yên Lạc'),
          (N'Thành phố Phúc Yên'),
          (N'Thành phố Vĩnh Yên')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Vĩnh Phúc'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Yên Bái — 9 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Lục Yên'),
          (N'Huyện Mù Căng Chải'),
          (N'Huyện Trạm Tấu'),
          (N'Huyện Trấn Yên'),
          (N'Huyện Văn Chấn'),
          (N'Huyện Văn Yên'),
          (N'Huyện Yên Bình'),
          (N'Thành phố Yên Bái'),
          (N'Thị xã Nghĩa Lộ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Yên Bái'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Điện Biên — 10 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Mường Chà'),
          (N'Huyện Mường Nhé'),
          (N'Huyện Mường Ảng'),
          (N'Huyện Nậm Pồ'),
          (N'Huyện Tuần Giáo'),
          (N'Huyện Tủa Chùa'),
          (N'Huyện Điện Biên'),
          (N'Huyện Điện Biên Đông'),
          (N'Thành phố Điện Biên Phủ'),
          (N'Thị xã Mường Lay')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Điện Biên'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đắk Lắk — 15 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Buôn Đôn'),
          (N'Huyện Cư Kuin'),
          (N'Huyện Cư M''gar'),
          (N'Huyện Ea H''leo'),
          (N'Huyện Ea Kar'),
          (N'Huyện Ea Súp'),
          (N'Huyện Krông A Na'),
          (N'Huyện Krông Bông'),
          (N'Huyện Krông Búk'),
          (N'Huyện Krông Năng'),
          (N'Huyện Krông Pắc'),
          (N'Huyện Lắk'),
          (N'Huyện M''Đrắk'),
          (N'Thành phố Buôn Ma Thuột'),
          (N'Thị xã Buôn Hồ')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đắk Lắk'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đắk Nông — 8 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cư Jút'),
          (N'Huyện Krông Nô'),
          (N'Huyện Tuy Đức'),
          (N'Huyện Đăk Glong'),
          (N'Huyện Đắk Mil'),
          (N'Huyện Đắk R''Lấp'),
          (N'Huyện Đắk Song'),
          (N'Thành phố Gia Nghĩa')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đắk Nông'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đồng Nai — 11 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cẩm Mỹ'),
          (N'Huyện Long Thành'),
          (N'Huyện Nhơn Trạch'),
          (N'Huyện Thống Nhất'),
          (N'Huyện Trảng Bom'),
          (N'Huyện Tân Phú'),
          (N'Huyện Vĩnh Cửu'),
          (N'Huyện Xuân Lộc'),
          (N'Huyện Định Quán'),
          (N'Thành phố Biên Hòa'),
          (N'Thành phố Long Khánh')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đồng Nai'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

/* Tỉnh Đồng Tháp — 12 quan/huyen */
INSERT INTO districts (province_id, district_name)
SELECT p.province_id, v.ten
  FROM (VALUES
          (N'Huyện Cao Lãnh'),
          (N'Huyện Châu Thành'),
          (N'Huyện Hồng Ngự'),
          (N'Huyện Lai Vung'),
          (N'Huyện Lấp Vò'),
          (N'Huyện Tam Nông'),
          (N'Huyện Thanh Bình'),
          (N'Huyện Tháp Mười'),
          (N'Huyện Tân Hồng'),
          (N'Thành phố Cao Lãnh'),
          (N'Thành phố Hồng Ngự'),
          (N'Thành phố Sa Đéc')
       ) AS v(ten)
  CROSS JOIN provinces p
 WHERE p.province_name = N'Tỉnh Đồng Tháp'
   AND NOT EXISTS (SELECT 1 FROM districts e
                    WHERE e.province_id = p.province_id
                      AND e.district_name = v.ten);

GO

DECLARE @t INT = (SELECT COUNT(*) FROM provinces);
DECLARE @q INT = (SELECT COUNT(*) FROM districts);
PRINT N'Migration 17: ' + CAST(@t AS NVARCHAR) + N' tinh/thanh, '
    + CAST(@q AS NVARCHAR) + N' quan/huyen.';
IF @t < 63 THROW 50017, N'Migration 17: thieu tinh — co the chua dung -f 65001.', 1;
GO
