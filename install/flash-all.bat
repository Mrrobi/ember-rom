@echo off
rem Flash Ember onto slot a of an LG G8X (mh2lm). The phone must be in fastboot
rem mode with an unlocked bootloader. Unpack the .img.xz files first (7-Zip).
rem Your firmware (bootloader, modem) is not touched. Slot b is not touched.
setlocal
set V=0.1
cd /d "%~dp0"
for %%f in (boot dtbo dsp vendor system) do (
    if not exist "ember-%V%-mh2lm-%%f.img" ( echo missing ember-%V%-mh2lm-%%f.img ^(unpack the .xz files first^) & exit /b 1 )
)
fastboot set_active a || exit /b 1
fastboot flash boot_a   ember-%V%-mh2lm-boot.img   || exit /b 1
fastboot flash dtbo_a   ember-%V%-mh2lm-dtbo.img   || exit /b 1
fastboot flash dsp_a    ember-%V%-mh2lm-dsp.img    || exit /b 1
fastboot flash vendor_a ember-%V%-mh2lm-vendor.img || exit /b 1
fastboot flash system_a ember-%V%-mh2lm-system.img || exit /b 1
fastboot flash vbmeta_a vbmeta-disabled.img        || exit /b 1
if "%1"=="--wipe" fastboot -w
echo Done. Coming from another ROM? Run with --wipe (erases all data) before the first boot.
echo Then: fastboot reboot
