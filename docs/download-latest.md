# Download Latest

**CIMTool 2.3.1** · released 09-Nov-2026, repackaged 04-Dec-2026 · [Release notes](release-notes.md)

  - **[Download CIMTool-2.3.1-win32.win32.x86_64.zip](https://github.com/cimug-org/CIMTool/releases/download/2.3.1-r2/CIMTool-2.3.1-win32.win32.x86_64.zip)** (Windows, 64-bit; about 625 MB). This link downloads the ZIP file directly.
  - The latest release of the CIMTool Command Line Interface (CLI) for CI/CD automation pipelines can be downloaded at [cimtool-cli.jar](https://github.com/cimug-org/CIMTool/releases/download/2.3.1/cimtool-cli.jar).
  - Looking for an older release? Every release of **CIMTool**, with its notes and files, is listed on the [CIMTool GitHub Releases page](https://github.com/cimug-org/CIMTool/releases).

## Installing CIMTool

Installation is simple. **CIMTool** does not use a Windows installer (such as an `.msi` or a setup `.exe`). You install it by extracting the ZIP file into a folder of your choice. Java is included in the ZIP, so there is nothing else to install, and no administrator rights are needed.

### Step 1 - Extract the ZIP

In File Explorer, right-click the downloaded ZIP file and select **Extract All...**.

![Right-click the CIMTool ZIP file and select Extract All](./images/DownloadExtractAllMenu.png "Right-click the ZIP and select Extract All...")

### Step 2 - Choose where to extract it

Windows suggests a folder inside your `Downloads` folder, named after the ZIP file:

![Windows default extract location inside the Downloads folder](./images/DownloadExtractDefaultFolder.png "Default extract location")

Changing this to the root of a drive, such as `C:\` or `D:\` if one is available, is recommended, although any folder can be used.

![Extract location changed to the root of the C: drive](./images/DownloadExtractToDriveRoot.png "Recommended extract location: the root of a drive")

!!! tip "Why the root of a drive?"

    - **Shorter paths.** **CIMTool** is built on Eclipse, and its `plugins` folder contains deeply nested folders with long names. Windows limits most file paths to 260 characters, so a long starting folder can make extraction or **CIMTool** itself fail with "path too long" errors.
    - **No double folder.** The ZIP already contains a `CIMTool-2.3.1` folder. Extracting to the suggested location gives `C:\Users\<you>\Downloads\CIMTool-2.3.1-win32.win32.x86_64\CIMTool-2.3.1\`. Extracting to `C:\` gives just `C:\CIMTool-2.3.1\`.
    - **A permanent home.** The `Downloads` folder is often cleared out. **CIMTool** also writes to its own `configuration` folder while it runs, so avoid protected folders such as `C:\Program Files`.
    - **Releases side by side.** Each release extracts to its own versioned folder (for example `C:\CIMTool-2.3.0` and `C:\CIMTool-2.3.1`), so you can keep an earlier release while you try a new one.

Select **Extract**.

### Step 3 - Launch CIMTool

When extraction is complete, open the new `CIMTool-2.3.1` folder and double-click `CIMTool.exe` to start **CIMTool**. You may want to pin it to Start or create a desktop shortcut.

![The extracted CIMTool-2.3.1 folder with CIMTool.exe](./images/DownloadExtractedFolder.png "CIMTool.exe in the extracted folder")

For your first project, continue with [Getting Started](getting-started.md).
