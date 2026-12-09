Screen Size - ปรับความละเอียดหน้าจอ Android (เทียบเท่า adb shell wm size)

Build:
  1. เปิดโฟลเดอร์ ScreenSize ใน Android Studio (Open)
  2. รอ Gradle sync เสร็จ
  3. Build > Build Bundle(s)/APK(s) > Build APK(s)
  4. ไฟล์อยู่ที่ app/build/outputs/apk/debug/app-debug.apk

ติดตั้งและให้สิทธิ์ (ถ้าเครื่องไม่มี root):
  adb install app-debug.apk
  adb shell pm grant com.example.screensize android.permission.WRITE_SECURE_SETTINGS

ถ้าเครื่องมี root แอปจะขอสิทธิ์ su เอง ไม่ต้อง grant

หลังกด "ใช้ค่านี้" ต้องกด "ใช้ต่อ" ภายใน 15 วินาที ไม่อย่างนั้นจะคืนค่าเดิมอัตโนมัติ

คืนค่าด้วย ADB:
  adb shell wm size reset
  adb shell wm density reset

Build ด้วย GitHub Actions (ไม่ต้องมี Android Studio):
  1. สร้าง repository ใหม่บน github.com
  2. อัปโหลดไฟล์ทั้งหมดในโฟลเดอร์ ScreenSize (รวมโฟลเดอร์ .github)
  3. ไปที่แท็บ Actions รอ "Build APK" ขึ้นเครื่องหมายถูกสีเขียว
  4. กดเข้าไปที่ run นั้น เลื่อนลงไปที่ Artifacts ดาวน์โหลด ScreenSize-apk
