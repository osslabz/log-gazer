; iscc /DAppVersion=x.y.z /DSourceDir=... /DOutDir=... log-gazer.iss
[Setup]
AppId={{6B0C1E52-6F3A-4C77-9E57-0F8E5B3A5C11}
AppName=Log Gazer
AppVersion={#AppVersion}
AppPublisher=osslabz
DefaultDirName={autopf}\Log Gazer
DefaultGroupName=Log Gazer
UninstallDisplayIcon={app}\log-gazer.exe
OutputDir={#OutDir}
OutputBaseFilename=log-gazer-{#AppVersion}-windows-setup
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
Compression=lzma2
SolidCompression=yes
DisableProgramGroupPage=yes
PrivilegesRequired=admin
ChangesAssociations=yes

[Files]
Source: "{#SourceDir}\log-gazer.exe"; DestDir: "{app}"
Source: "{#SourceDir}\LICENSE"; DestDir: "{app}"
Source: "{#SourceDir}\NOTICE"; DestDir: "{app}"
Source: "{#SourceDir}\licenses\*"; DestDir: "{app}\licenses"; Flags: recursesubdirs

[Icons]
Name: "{autoprograms}\Log Gazer"; Filename: "{app}\log-gazer.exe"

; Open with only: never write the default value of .log or .txt, that stays the user's choice.
[Registry]
Root: HKA; Subkey: "Software\Classes\Applications\log-gazer.exe"; ValueType: string; ValueName: "FriendlyAppName"; ValueData: "Log Gazer"; Flags: uninsdeletekey
Root: HKA; Subkey: "Software\Classes\Applications\log-gazer.exe\shell\open\command"; ValueType: string; ValueData: """{app}\log-gazer.exe"" ""%1"""
Root: HKA; Subkey: "Software\Classes\Applications\log-gazer.exe\SupportedTypes"; ValueType: string; ValueName: ".log"; ValueData: ""
Root: HKA; Subkey: "Software\Classes\Applications\log-gazer.exe\SupportedTypes"; ValueType: string; ValueName: ".txt"; ValueData: ""
; OpenWithProgids takes a ProgID, so the ProgID carries the open command too.
Root: HKA; Subkey: "Software\Classes\LogGazer.TextFile"; ValueType: none; Flags: uninsdeletekey
Root: HKA; Subkey: "Software\Classes\LogGazer.TextFile\shell\open\command"; ValueType: string; ValueData: """{app}\log-gazer.exe"" ""%1"""
Root: HKA; Subkey: "Software\Classes\.log\OpenWithProgids"; ValueType: string; ValueName: "LogGazer.TextFile"; ValueData: ""; Flags: uninsdeletevalue
Root: HKA; Subkey: "Software\Classes\.txt\OpenWithProgids"; ValueType: string; ValueName: "LogGazer.TextFile"; ValueData: ""; Flags: uninsdeletevalue
