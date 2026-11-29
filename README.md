# Galactic Purpose (`0.1.0-alpha.1` — Erken Geliştirme / WIP)

> **⚠️ UYARI / WORK-IN-PROGRESS NOTICE**
>
> **TR:** Bu proje **henüz tamamlanmamıştır (erken alfa / prototip aşamasındadır)** ve son kullanıcı için nihai bir sürüm değildir. Mekanikler, denge değerleri, modeller, dokular, ses miksajı ve performans optimizasyonları aktif olarak geliştirilmektedir. Hata (bug) veya eksikliklerle karşılaşabilirsiniz; şu an yalnızca **erken test ve geri bildirim** amacıyla paylaşılmaktadır.
>
> **EN:** This project is an **early work-in-progress (`0.1.0-alpha.1`) prototype**. It is **not finished or production-ready**—gameplay systems, assets, textures, audio balance, and UI are under active development and shared primarily for friend playtesting and feedback.

> **🪐 GALACTICRAFT 5 (GC5) UYUMLULUK NOTU / GC5 COMPATIBILITY ROADMAP**
>
> **TR:** Galacticraft 5 (GC5) çıkana kadar Galactic Purpose, sıfır dış mod bağımlılığıyla **kendi yerleşik Mars boyutunu ve gezegensel dünyalaştırma sistemini** içerir. Galacticraft 5 yayınlandığında mod, **GC5 ile tam uyumlu** hâle getirilecektir.
>
> **EN:** Until Galacticraft 5 (GC5) is released, Galactic Purpose runs completely standalone (zero external mod dependencies) and includes its own **built-in Mars dimension and planetary terraforming system**. Once Galacticraft 5 launches, Galactic Purpose will be updated for **full GC5 compatibility**.

---

## Temel Özellikler / Highlights (WIP)
- **9×6×9 Çok Bloklu Gemi Tersanesi (`Starship Shipyard`):** Tek blok tezgâh yerine 4 köşe vinçli, lazer kaynak köprülü 9×6×9 tersane (Yapı Birleştirici asası ile kurulabilir); 8 gemi modülü + `100k RF` ile 5 saniyelik kaynak animasyonuyla gemiyi doğrudan pistte inşa eder ve park eden gemilerin gövdesini otomatik onarıp RF şarj eder.
- **Fiziksel 3B Horizon Lander Uzay Aracı:** Gerçek yerçekimi, atmosfer/vakum dinamiği, `0–100%` kademeli gaz, VTOL (`81°`) ↔ Jet (`0°`) vektör iticiler, `+9°` ağırlık merkezi dengeli **Hover Modu (`[R]`)**, kanat yatırarak kavisli dönüş, yakıt akışı, gövde hasarı/onarımı ve havada tek tuşla en müsait düzlüğe **Oto-İniş (`[G]`)**.
- **Çok Oyunculu (Co-op) & Filo Desteği:** Tek gemide **4 oyuncuya kadar** ortak yolculuk ve aynı `orbital_transit` kabininde birlikte geçiş, **Dünya/Sunucu Ortak Görev İlerlemesi**, 2+ gemi için en az 26 blok mesafeli **çakışmasız iniş** ve **kalkış noktasına dönüş hafızası**.
- **3 Kademeli Astronot Keşif Çantası (`[B]`):** 27 / 45 / 54 slotluk yükseltilebilir uzay çantaları (yükseltmede eşyalar korunur; Tier 2 ve 3 içindeki pillerden zırh kalkanını otomatik besler, Tier 3 lav/ateş korumalıdır).
- **Güneş Çöküşü, Mars Dünyalaştırma & 6 Sektörlü Manyetosfer:** Dünya güneş istikrarsızlığı fazları, 3 evreli canlı Mars dünyalaştırma (eriyen kutup buzları, okyanuslar, biyosfer florası), Kızıl Dev CME fırtınaları, kurşun beton sığınak sızıntı kontrolü ve 6 sektörlü Manyetosfer Kule ağı.
- **4 Ötegezegen, 7×7×7 Aether Reaktörü & Yıldız Mühendisliği Finali:** `Hephaestus-IV`, `Pelagia-9`, `Nyx-0`, `Sanctuary`, Erebus Kara Deliği gelgit yerçekimi, Yapı Birleştirici asası uyumlu 7×7×7 Aether Reaktörü, ölen Kızıl Dev Güneşi solucan deliğiyle yutma, yeni yıldız ateşleme ve Dünya'yı yeniden yeşertme finali.

---

## 🎮 Oyun İçi Test Komutları / In-Game Test Commands

> Komutları sohbette çalıştırabilmek için dünyada Hileler / OP (`permission level 2`) açık olmalıdır.

### 1. En Hızlı Tersane, Reaktör ve Solucan Deliği Kurulumları
```mcfunction
# 9x6x9 Gemi Tersanesi (enerjili + 8 modül hazır)
/galacticpurpose shipyard build

# 7x7x7 Aether Reaktörü (yakıtlı + soğutmalı hazır)
/galacticpurpose reactor build

# 45x41x45 Devasa Solucan Deliği + Pist + Horizon Lander
/galacticpurpose wormhole build colossal stable hephaestus_iv
/galacticpurpose wormhole build colossal stable pelagia_9
/galacticpurpose wormhole build colossal stable nyx_0
/galacticpurpose wormhole build colossal stable sanctuary
```

Diğer Solucan Deliği / Çöküş / Gemi komutları:
```mcfunction
/galacticpurpose wormhole build colossal unstable
/galacticpurpose wormhole build small stable hephaestus_iv
/galacticpurpose wormhole collapse colossal
/galacticpurpose ship spawn
/galacticpurpose transit hephaestus_iv
```

### 2. Gezegen Işınlanma, Yörünge Gelgit Fazı & Yıldız Mühendisliği Finali
```mcfunction
/galacticpurpose goto mars
/galacticpurpose goto hephaestus_iv
/galacticpurpose goto pelagia_9
/galacticpurpose goto nyx_0
/galacticpurpose goto sanctuary
/galacticpurpose return

/galacticpurpose orbit zenith
/galacticpurpose orbit horizon
/galacticpurpose orbit nadir

/galacticpurpose testkit stellar
/galacticpurpose stellar void_orbit
/galacticpurpose stellar earth_orbit
```

### 3. Dünya Güneş Çöküşü & Mars Dünyalaştırma Testleri
```mcfunction
/galacticpurpose codex
/galacticpurpose status
/galacticpurpose setday 30

/galacticpurpose mars status
/galacticpurpose mars testmode true
/galacticpurpose mars set 50 50 50
/galacticpurpose mars redgiant true
/galacticpurpose mars storm countdown
/galacticpurpose mars storm warning
/galacticpurpose mars storm active
```

### 4. Hızlı Eşya Alma (`/give`)
```mcfunction
/give @s galacticpurpose:structure_assembler
/give @s galacticpurpose:expedition_backpack
/give @s galacticpurpose:cargo_backpack
/give @s galacticpurpose:ark_backpack
/give @s galacticpurpose:flight_director
/give @s galacticpurpose:starship_fuel_cell 16
/give @s galacticpurpose:mission_codex
```

---

## 🚀 Kontroller (Özet)
- **Keşif Çantası:** Envanterdeyken `[B]` veya elde Sağ Tık
- **Gemiye Binme / Kargo:** Sağ Tık ile bin (en fazla 4 kişi) · `Shift + Sağ Tık` veya gemideyken `[I]` ile kargo/yakıt ekranı
- **Manuel Fiziksel Uçuş:** `[Space / Ctrl]` Gaz · `[W / S]` Burun · `[A / D]` Kanat Yatırma & Kavis · `[Q / E]` RCS Sapma · `[R]` Hover Modu (`+9°`) · `[V]` VTOL / Jet · `[L]` İniş Takımı · `[X]` Gaz Kes · `[G]` Havada Oto-İniş / Yerde Yörünge veya Pist Ateşlemesi
- **Yörünge Kabini (`orbital_transit`):** `[Shift]` Manyetik Bot · Köprü koltuklarına Sağ Tık · Varış sayacı bitince `[G]` (veya ön Köprü Dümeni) ile atmosfere / solucan deliğine gir
- **Uçuş Yönlendirici (`Flight Director`):** Park hâlindeki gemiye Sağ Tıkla (bağlar), ardından `6–1000 m` mesafedeki herhangi bir bloğa Sağ Tıkla

---

## 🛠️ Kurulum ve Geliştirici Komutları
- **Hedef Sürüm:** Minecraft `1.21.1` • Fabric Loader `0.20.1+` • Fabric API `0.116.17+1.21.1` • Java `21+`
- **TeamReborn Energy `4.1.0`:** Mod `.jar` içine gömülüdür (`include`).

Windows'ta tek tıkla test sürümünü açmak için repo ana klasöründeki **[run-test-client.bat](run-test-client.bat)** dosyasına **çift tıklayabilirsiniz** (doğrudan `.\gradlew.bat runClient` başlatır).

Kaynaktan komut satırıyla açmak veya `.jar` derlemek için:
```bash
# Doğrudan geliştirici istemcisini başlat
./gradlew runClient

# Derlenebilir mod .jar paketini oluştur (build/libs/ altında çıkar)
./gradlew build

# Tüm JUnit birim testlerini + Fabric GameTest süitini çalıştır
./gradlew test runGameTest
```
*(Windows PowerShell'de `./gradlew` yerine `.\gradlew.bat` kullanabilirsiniz.)*

---

## 📜 Lisans & Ses Kaynakçası
- Kod ve özgün varlıklar **[MIT License](LICENSE)** altındadır.
- Roket motor sesleri kamu malı **NASA** kayıtlarından (`CC PDM 1.0`) türetilmiştir — detaylar için [CREDITS.md](CREDITS.md).
