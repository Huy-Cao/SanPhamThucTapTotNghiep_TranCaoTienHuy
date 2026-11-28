# Máy chủ API nội bộ (CN-74)

Thư mục này **KHÔNG** nằm trong module ứng dụng Android, và đó là chủ đích.

## Vì sao tách ra

Mã ở đây chạy trên máy chủ nội bộ của công ty, không bao giờ được đóng gói vào
tệp cài đặt trên máy người dùng. Để chung trong module ứng dụng thì:

- Mã máy chủ bị đưa vào tệp cài đặt, làm lộ chính cấu trúc mà nó sinh ra để che.
- Nó dùng `com.sun.net.httpserver` — lớp này **không có trên Android**. Biên dịch
  trên máy tính thì qua, cài lên điện thoại mới hỏng, và đó là kiểu lỗi tệ nhất:
  chỉ lộ ra khi đã tới tay người dùng.

Ranh giới thư mục làm cho điều đó không thể xảy ra do nhầm lẫn.

## Cách chạy

Máy chủ dùng lại **nguyên vẹn** tầng `domain/` và `data/` của ứng dụng — không
sửa một dòng nào. Điều này làm được vì hai tầng đó vốn không phụ thuộc Android,
và điều đó đã được chứng minh suốt dự án bởi việc toàn bộ kiểm thử chạy trên máy
tính chứ không cần máy ảo Android.

```
javac -cp <jtds.jar> -d out \
      app/src/main/java/com/example/appchamsocbenhnhan/{core,data,domain}/**/*.java \
      server/src/main/java/com/example/appchamsocbenhnhan/api/*.java
java  -cp out:<jtds.jar> com.example.appchamsocbenhnhan.api.ApiMain
```

Chuỗi kết nối cơ sở dữ liệu đọc từ biến môi trường của **máy chủ**, không nằm
trong mã và không đi kèm ứng dụng.

## Trạng thái

Đã xong: khung máy chủ, xác thực, cấp và thu hồi mã phiên, chặn dò mật khẩu,
phân quyền theo từng đường dẫn ở phía máy chủ, và các đường dẫn nghiệp vụ tiêu
biểu đủ để kiểm chứng ba tính chất bảo mật cốt lõi.

Còn lại: chuyển nốt các màn hình sang gọi API thay vì gọi thẳng tầng dịch vụ.
Việc này nhiều nhưng máy móc — không còn câu hỏi thiết kế nào chưa trả lời.

## Kiểm thử

`ApiSecurityTest` nằm ở `server/src/test/java/` chứ không ở `app/src/test/java/`,
vì cùng một lý do đã nêu ở trên: biên dịch trong module Android thì
`com.sun.net.httpserver` không tồn tại trên lớp đường dẫn, nên `gradlew test`
không chạy nổi dù chỉ một bài. Bài này dùng lại `TestDb` của bộ kiểm thử ứng dụng
(cùng gói), nên hai cây mã nguồn phải nằm chung trên `-sourcepath`:

```
javac -cp <jtds.jar>:<junit.jar>:<hamcrest.jar> -d out \
      -sourcepath app/src/main/java:app/src/test/java:server/src/main/java \
      server/src/test/java/com/example/appchamsocbenhnhan/ApiSecurityTest.java
java  -cp out:<các jar trên> org.junit.runner.JUnitCore \
      com.example.appchamsocbenhnhan.ApiSecurityTest
```
