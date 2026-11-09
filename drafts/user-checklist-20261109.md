# TIWARI test APK - user checklist (draft 2026-11-09, Hinglish)

Ye DEBUG TEST build hai, final update nahi. Sirf testing ke liye, spare phone ke liye.
Package: com.tiwari.browser.one (debug signer). Purani delivered copy ke upar install NAHI hoga
(signature alag hai) - spare phone par ho toh purani copy pehle uninstall kar de (spare phone
par data loss ka koi sawaal nahi). Agar phone purani copy ke saath conflict dikhaye toh wahi
karana hai.

Evidence: har step ka screenshot, aur jahan likha hai wahan screen recording. WhatsApp par wapas bhejna.
Secure pages par Android screenshot block kar sakta hai - wahi block ISI baat ka proof hai (neeche step 4).

1. INSTALL + SMOKE (Android version smoke)
   - APK install karo, app kholo, home page load ho.
   - 2-3 websites kholo, ek video wali page bhi.
   - Screenshot: home page + ek open site.
   - Batao: phone ka model aur Android version (Settings > About phone).

2. SECURE PAGE KHULNA (check 2: extension page in-tab)
   - Menu se Notes (ya Offline/PassGen) kholo.
   - Page ek tab mein khulna chahiye; address bar mein tiwari:// jaisa internal address dikhe.
   - Screenshot: khuli hui Notes page address ke saath (agar screenshot block ho toh woh bhi batao - step 4 ka proof ban jaayega).

3. NOTE SAVE (session data)
   - Ek test note likho, save karo. List mein dikhe.
   - Screenshot: saved note list mein.

4. RECENTS MEIN TEXT NA DIKHE (check 6/7 - FLAG_SECURE)
   - Notes page khuli rakho, recents button dabao.
   - App ka card mein note ka TEXT nahi dikhna chahiye (blank/hona chahiye).
   - Screenshot: recents view. (Agar Android screenshot block kare secure page par, us block ka photo dusre phone se ya batao - wahi PASS ka proof hai.)

5. APP KILL KE BAAD (check 9c / 5)
   - Recents se app ko swipe karke band karo. App dobara kholo.
   - Notes page ka purana text bina unlock ke wapas NAHI aana chahiye.
   - Screen recording ya 2 screenshots: swipe-away, phir reopen ke baad ki screen.

6. LOCK PROMPT (check 8 lock)
   - Notes/private tab ka lock prompt aaye (agar feature on hai).
   - Screenshot: lock prompt.

7. PASSGEN + CLIPBOARD (check 8 clipboard)
   - PassGen kholo, password generate karo, Copy dabao.
   - Kahin (jaise kisi text field mein) paste karo - paste ho jaana chahiye.
   - Android 13+ par copy karne par jo preview popup aata hai usme password MASKED/sensitive dikhe.
   - Screenshot: clipboard preview (masked dikhna chahiye).

8. ORIENTATION (orientation check)
   - Kisi page par video fullscreen karo, phone ghumao (portrait/landscape).
   - Wapas normal aana chahiye, app atakna nahi chahiye.
   - Screen recording: fullscreen + rotate.

9. BOOKMARK FOLDER RENAME (rename dialog)
   - Bookmark folder rename karo - pehle confirm/dialog aana chahiye.
   - Screenshot: rename dialog.

10. DNS CHOOSER (DNS effect - partial)
    - Privacy page ka in-tab Secure DNS chooser kholo, ek option chuno.
    - Status text us setting ke hisaab se badalna chahiye.
    - Screenshot: chooser + status. (Engine-level proof is build mein nahi de sakte - partial.)

11. CLEAR-ON-START (clear-on-start)
    - Settings mein clear-on-start on karo, kuch browse karo, app poori tarah band karke kholo.
    - Purana data clear hona chahiye.
    - 2 screenshots: band karne se pehle, phir reopen ke baad.

Jo cheez is checklist se cover NAHI hogi: crash/log scan (technical, adb chahiye) - wo NOTRUN rahega jab tak koi device-access route na mile.

Rules: koi bhi step FAIL ho ya app crash kare, usi point ka screenshot/screen recording + kya kiya tha bhejna. Sab screenshots WhatsApp par. Koi bhi step skip mat karna bina bataye.
