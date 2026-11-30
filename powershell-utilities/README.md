# PowerShell Utilities

This folder contains PowerShell utilities and scripts used across the workspace.

## Scripts

- `merge-pdfs.ps1` — helper script to merge PDF files.
- `extract-frames-from-video.ps1` — extracts specific frames from a video file at target timestamps using FFmpeg.

## Usage

Run scripts from PowerShell (Windows) or `pwsh` on other platforms:

```powershell
# Merge PDF files
./merge-pdfs.ps1 -InputFolder . -Output combined.pdf

# Extract specific video frames (in seconds)
./extract-frames-from-video.ps1 -from "C:\path\to\video.mp4" -seconds 1,2,3
```
