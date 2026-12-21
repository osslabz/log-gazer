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

[Files]
Source: "{#SourceDir}\log-gazer.exe"; DestDir: "{app}"
Source: "{#SourceDir}\LICENSE"; DestDir: "{app}"
Source: "{#SourceDir}\NOTICE"; DestDir: "{app}"
Source: "{#SourceDir}\licenses\*"; DestDir: "{app}\licenses"; Flags: recursesubdirs

[Icons]
Name: "{autoprograms}\Log Gazer"; Filename: "{app}\log-gazer.exe"
