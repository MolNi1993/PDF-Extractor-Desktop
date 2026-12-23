; Installationsprogramm für Windows (je Benutzer, ohne Administratorrechte)
; Aufruf: makensis -DAPPVER=2.0 -DSTAGE=<Programmdateien> -DOUTFILE=<Setup.exe> -DROOT=<Projektordner> installer.nsi
Unicode true
ManifestDPIAware true
RequestExecutionLevel user
SetCompressor /SOLID lzma
SetCompressorDictSize 64

!define APPNAME "PDF Extractor"
!define APPEXE "PDFExtractor.exe"
!define PUBLISHER "MolNi1993"
!define APPURL "https://github.com/MolNi1993/PDF-Extractor-Desktop"
!define APPREG "Software\${APPNAME}"
!define UNINSTKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\${APPNAME}"
!define CTXKEY "Software\Classes\SystemFileAssociations\.pdf\shell\PDFExtractor"
!define PROGID "PDFExtractor.pdf"

!include "MUI2.nsh"
!include "FileFunc.nsh"
!include "LogicLib.nsh"
!include "x64.nsh"
!include "WinVer.nsh"

Name "${APPNAME}"
OutFile "${OUTFILE}"
InstallDir "$LOCALAPPDATA\Programs\${APPNAME}"
InstallDirRegKey HKCU "${APPREG}" "InstallDir"
BrandingText "${APPNAME} ${APPVER}"
VIProductVersion "${APPVER}.0.0"
VIAddVersionKey /LANG=1033 "ProductName" "${APPNAME}"
VIAddVersionKey /LANG=1033 "FileDescription" "${APPNAME} Setup"
VIAddVersionKey /LANG=1033 "CompanyName" "${PUBLISHER}"
VIAddVersionKey /LANG=1033 "LegalCopyright" "© 2026 ${PUBLISHER}, Apache License 2.0"
VIAddVersionKey /LANG=1033 "FileVersion" "${APPVER}"
VIAddVersionKey /LANG=1033 "ProductVersion" "${APPVER}"

!define MUI_ICON "${ROOT}/packaging/icon/icon.ico"
!define MUI_UNICON "${ROOT}/packaging/icon/icon.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "${ROOT}/packaging/windows/sidebar.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "${ROOT}/packaging/windows/sidebar.bmp"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APPEXE}"
!define MUI_FINISHPAGE_RUN_TEXT "$(RunNow)"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "${ROOT}/LICENSE"
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

; Sprache von Windows, sonst Englisch
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "German"
!insertmacro MUI_LANGUAGE "French"
!insertmacro MUI_LANGUAGE "Spanish"
!insertmacro MUI_LANGUAGE "PortugueseBR"
!insertmacro MUI_LANGUAGE "Russian"
!insertmacro MUI_LANGUAGE "SimpChinese"
!insertmacro MUI_LANGUAGE "Hindi"
!insertmacro MUI_LANGUAGE "Arabic"
!include "${ROOT}/packaging/windows/installer_texts.nsh"

Function .onInit
  ${IfNot} ${RunningX64}
  ${OrIfNot} ${AtLeastWin10}
    MessageBox MB_ICONSTOP "${APPNAME}: Windows 10/11 (64-bit)" /SD IDOK
    Abort
  ${EndIf}
FunctionEnd

; Umbenennen gelingt unter Windows nur, wenn keine Datei im Ordner geöffnet ist
!macro WAITCLOSED un
Function ${un}WaitClosed
  ${IfNot} ${FileExists} "$INSTDIR\runtime\*.*"
    Return
  ${EndIf}
  SetOutPath "$TEMP"
  retry:
  ClearErrors
  Rename "$INSTDIR\runtime" "$INSTDIR\runtime.check"
  ${If} ${Errors}
    MessageBox MB_RETRYCANCEL|MB_ICONEXCLAMATION "$(StillRunning)" /SD IDCANCEL IDRETRY retry
    SetErrorLevel 3
    Quit
  ${EndIf}
  Rename "$INSTDIR\runtime.check" "$INSTDIR\runtime"
FunctionEnd
!macroend
!insertmacro WAITCLOSED ""
!insertmacro WAITCLOSED "un."

Section "$(SecMain)" SEC_MAIN
  SectionIn RO
  Call WaitClosed
  SetOutPath "$INSTDIR"
  ; ältere Programmdateien entfernen (Einstellungen und Protokolle liegen im Benutzerordner)
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  RMDir /r "$INSTDIR\licenses"
  File /r "${STAGE}/*"
  WriteRegStr HKCU "${APPREG}" "InstallDir" "$INSTDIR"

  CreateShortCut "$SMPROGRAMS\${APPNAME}.lnk" "$INSTDIR\${APPEXE}"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKCU "${UNINSTKEY}" "DisplayName" "${APPNAME}"
  WriteRegStr HKCU "${UNINSTKEY}" "DisplayVersion" "${APPVER}"
  WriteRegStr HKCU "${UNINSTKEY}" "Publisher" "${PUBLISHER}"
  WriteRegStr HKCU "${UNINSTKEY}" "URLInfoAbout" "${APPURL}"
  WriteRegStr HKCU "${UNINSTKEY}" "DisplayIcon" "$INSTDIR\${APPEXE}"
  WriteRegStr HKCU "${UNINSTKEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINSTKEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${UNINSTKEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${UNINSTKEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINSTKEY}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "${UNINSTKEY}" "EstimatedSize" "$0"
SectionEnd

Section "$(SecDesk)" SEC_DESK
  CreateShortCut "$DESKTOP\${APPNAME}.lnk" "$INSTDIR\${APPEXE}"
SectionEnd

Section "$(SecCtx)" SEC_CTX
  WriteRegStr HKCU "${CTXKEY}" "" "$(CtxText)"
  WriteRegStr HKCU "${CTXKEY}" "Icon" "$INSTDIR\${APPEXE}"
  WriteRegStr HKCU "${CTXKEY}\command" "" '"$INSTDIR\${APPEXE}" "%1"'
  ; Eintrag unter „Öffnen mit“; das Standardprogramm für PDFs bleibt unverändert
  WriteRegStr HKCU "Software\Classes\${PROGID}" "" "PDF"
  WriteRegStr HKCU "Software\Classes\${PROGID}" "FriendlyTypeName" "PDF"
  WriteRegStr HKCU "Software\Classes\${PROGID}\Application" "ApplicationName" "${APPNAME}"
  WriteRegStr HKCU "Software\Classes\${PROGID}\DefaultIcon" "" "$INSTDIR\${APPEXE},0"
  WriteRegStr HKCU "Software\Classes\${PROGID}\shell\open\command" "" '"$INSTDIR\${APPEXE}" "%1"'
  WriteRegNone HKCU "Software\Classes\.pdf\OpenWithProgids" "${PROGID}"
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd

Section "Uninstall"
  Call un.WaitClosed
  Delete "$SMPROGRAMS\${APPNAME}.lnk"
  Delete "$DESKTOP\${APPNAME}.lnk"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  RMDir /r "$INSTDIR\licenses"
  Delete "$INSTDIR\${APPEXE}"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${CTXKEY}"
  DeleteRegKey HKCU "Software\Classes\${PROGID}"
  DeleteRegValue HKCU "Software\Classes\.pdf\OpenWithProgids" "${PROGID}"
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
  DeleteRegKey HKCU "${UNINSTKEY}"
  DeleteRegKey HKCU "${APPREG}"
  ; Einstellungen und Protokolle in %LOCALAPPDATA%\PDF Extractor bleiben erhalten
SectionEnd
