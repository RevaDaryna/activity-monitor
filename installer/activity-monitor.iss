; Скрипт інсталятора Inno Setup для "Монітора активності системи".
; Збирається скриптом build-installer.ps1, який передає SourceDir і AppVersion.

#ifndef AppVersion
  #define AppVersion "1.0.0"
#endif
#ifndef SourceDir
  #define SourceDir "..\target\dist\image\ActivityMonitor"
#endif

[Setup]
AppId={{8F3B5C2A-6D41-4E9B-9A57-2C1E7D4B6A10}
AppName=Монітор активності системи
AppVersion={#AppVersion}
AppPublisher=Рева Дарина, ІА-43
; Встановлення для поточного користувача: права адміністратора не потрібні.
PrivilegesRequired=lowest
DefaultDirName={localappdata}\Programs\ActivityMonitor
DefaultGroupName=Монітор активності системи
DisableProgramGroupPage=yes
OutputBaseFilename=ActivityMonitor-{#AppVersion}-setup
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
UninstallDisplayIcon={app}\ActivityMonitor.exe

[Languages]
Name: "ukrainian"; MessagesFile: "compiler:Languages\Ukrainian.isl"

[Tasks]
Name: "desktopicon"; Description: "Створити ярлик на робочому столі"; GroupDescription: "Додаткові ярлики:"

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{userprograms}\Монітор активності системи"; Filename: "{app}\ActivityMonitor.exe"
Name: "{userdesktop}\Монітор активності системи"; Filename: "{app}\ActivityMonitor.exe"; Tasks: desktopicon
; Автозапуск сервісу збору під час входу користувача у Windows.
Name: "{userstartup}\Activity Monitor Service"; Filename: "{app}\ActivityMonitorService.exe"

[Run]
; Запускаємо сервіс одразу після встановлення, щоб не чекати наступного входу у Windows.
Filename: "{app}\ActivityMonitorService.exe"; Flags: nowait
Filename: "{app}\ActivityMonitor.exe"; Description: "Відкрити Монітор активності системи"; Flags: nowait postinstall skipifsilent

[UninstallRun]
; Перед видаленням зупиняємо сервіс, інакше його файли будуть зайняті.
Filename: "{sys}\taskkill.exe"; Parameters: "/F /IM ActivityMonitorService.exe"; Flags: runhidden; RunOnceId: "StopService"
Filename: "{sys}\taskkill.exe"; Parameters: "/F /IM ActivityMonitor.exe"; Flags: runhidden; RunOnceId: "StopClient"

[Code]
// Під час перевстановлення (оновлення) спершу зупиняємо запущені копії програми.
function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  ResultCode: Integer;
begin
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /IM ActivityMonitorService.exe', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /IM ActivityMonitor.exe', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Result := '';
end;
