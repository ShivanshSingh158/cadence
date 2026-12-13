# OshoStream Audio Mastering (PC Script)

Cleans 1970s/80s tape hiss and room hum from Osho World MP3s and masters them to `-16 LUFS` with a **Natural Warmth** voice profile.

## Setup
```powershell
pip install -r requirements.txt
```
*(Requires `ffmpeg` in PATH — already installed on this machine.)*

## Usage

**Download & master directly from Osho World (e.g., Maha Geeta talks 1–10):**
```powershell
python master_osho.py --series maha-geeta-by-osho-01-91 --episodes 1-10 --output-dir ./mastered
```

**Master existing local MP3s:**
```powershell
python master_osho.py --input-dir ./my_raw_mp3s --output-dir ./mastered
```

## Using mastered files in the Android app
Copy the `.mp3` files from `./mastered` into your phone at:
`Android/data/com.oshostream.app/files/mastered/`

Whenever you play a talk in **OshoStream**, the app automatically checks that folder first and plays your studio-mastered file instead of streaming!
