# Soundofsight
# Sounds of Sight — Offline AI Navigation Assistant for the Visually Impaired

An offline Android mobile application that detects surrounding obstacles in real time and delivers instant voice guidance, helping visually impaired users navigate indoor and outdoor environments safely without internet dependency.

## Key Features
- **Real-Time Object Detection:** Identifies everyday obstacles, vehicles, and indoor objects directly on-device using YOLO.
- **Offline Audio Guidance:** Converts detected object labels and spatial cues into clear, low-latency voice alerts via Android Text-to-Speech (TTS).
- **Zero-Internet Architecture:** Runs completely offline on the smartphone, ensuring privacy and reliability in low-connectivity areas.

## Tech Stack
- **Platform:** Android (Java / Kotlin)
- **Computer Vision:** YOLO (On-device inference)
- **Audio Engine:** Android Native Text-to-Speech (TTS)

## How It Works
1. **Camera Capture:** Captures live camera frames continuously at optimized intervals to balance battery and speed.
2. **On-Device Inference:** Processes frames locally through the YOLO detection pipeline to classify obstacles.
3. **Audio Feedback:** Filters duplicate alerts so the user hears only relevant, prioritized voice prompts.

## Recognition & Milestones
- Developed as a Real-Time Research Project (RRP) at Vignana Bharathi Institute of Technology (VBIT).
- Submitted as an assistive technology innovation proposal to the MSME portal.
