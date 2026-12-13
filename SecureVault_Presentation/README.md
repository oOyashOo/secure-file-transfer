# SecureVault Presentation Package

**Project:** SecureVault – Secure File Transfer System  
**Student:** Yash Somani (B.E. Information Technology, MBM University, Jodhpur)

---

## Contents of `SecureVault_Presentation/`

1. **`SecureVault_Project_Presentation.pptx`**  
   A 14-slide, 16:9 widescreen interactive PowerPoint deck featuring:
   - Cybersecurity dark navy & graphite visual design with electric green/cyan accents.
   - Clickable top navigation bar (`Home`, `Overview`, `Architecture`, `Security`, `Encryption`, `Sharing`, `Live Demo`, `Conclusion`) and consistent footer navigation (`Prev`, slide counter, `Next`).
   - Interactive Table of Contents on Slide 1 and interactive architecture component jump buttons on Slide 5.
   - Step-by-step native PowerPoint click-to-reveal animations for workflows (Auth, AES-256-GCM Encryption/Decryption, SHA-256 Integrity, Friends & Sharing, Public QR Delivery, Security Dashboard).
   - Genuine screenshots captured directly from the running SecureVault application on Slide 12.
   - Comprehensive, natural spoken English **Presenter Notes** embedded on every slide (Slides 1–14) for a 10–12 minute project evaluation.

2. **`SecureVault_Architecture.png`**  
   High-resolution (`2400 × 1350`) architectural blueprint generated directly from the Spring Boot source code, illustrating the Client Tier, Security Filter Chain, REST Controllers, Business & Crypto Services, Object Storage Abstraction, Key Storage Provider, and 13-table MySQL schema.

3. **`SecureVault_Viva_Preparation.md`**  
   26 expected external examiner viva questions with accurate, code-grounded technical answers written in clear English.

4. **`README.md`** (this file)  
   Presentation usage guide, interactive controls reference, and instructions for updating screenshots or slides.

---

## Opening & Presenting in Microsoft PowerPoint

1. Open `SecureVault_Project_Presentation.pptx` in **Microsoft PowerPoint** (desktop version recommended so all native hyperlinks and animations run smoothly; no internet connection is required).
2. Press **`F5`** (or click **Slide Show → From Beginning**) to enter full-screen presenter mode.
3. If presenting with a dual screen or laptop + projector, enable **Presenter View** (`Alt + F5` in PowerPoint) to read your **Speaker Notes** on your laptop while the projector displays clean slides to the faculty panel.

### Interactive Controls Guide
- **Top Navigation Bar (Slides 2–14):** Click any pill (`Home`, `Overview`, `Architecture`, `Security`, `Encryption`, `Sharing`, `Live Demo`, `Conclusion`) at any moment to jump straight to that topic during Q&A.
- **Slide 1 Table of Contents:** Click any of the 12 numbered section pills at the bottom of Slide 1 (or **Start Presentation →**) to jump directly into any module.
- **Slide 5 Architecture Explorer:** Click any of the 7 right-hand component buttons to navigate directly from the system diagram to the corresponding deep-dive slide.
- **Step-by-Step Reveals:** On workflow slides (Slides 1, 3, 6, 7, 8, 9, 10, 11), press **`Space`**, **`Enter`**, or **`→` (Right Arrow)** to advance stages one by one as you explain them. Press **`←` (Left Arrow)** or click **`← Prev`** / **`Next →`** in the footer to move cleanly between slides in standard linear mode.

---

## Replacing Screenshots or Editing Placeholders

- Slide 12 currently embeds genuine dark-theme captures from the running local SecureVault build (`Dashboard`, `My Vault`, `Security Center`, and `Public Share Link`).
- To swap any screenshot with a newer capture (for example, showing 2FA enabled or a live uploaded file from your presentation day):
  1. Open Slide 12 in PowerPoint.
  2. Right-click the screenshot inside its framed card and choose **Change Picture → This Device...**
  3. Select your updated PNG/JPG capture—the card border and caption remain aligned automatically.
- To update the architecture diagram: replace `SecureVault_Architecture.png` or right-click the diagram on Slide 5 and select **Change Picture**.
