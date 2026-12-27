/*
 * MIT License
 * Copyright (c) 2026 Valentyn Kolesnikov <0009-0003-9608-3364@orcid.org>
 *
 * Swing port of the "E-Rechnung" HTML application.
 * Requires Java 17+
 */
package com.github.erechnungj;

import com.github.underscore.Json;

import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.ResolverStyle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.Currency;
import java.util.Deque;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;
import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

public class EInvoiceApp {

    /* ===================== I18N ===================== */
    static final String AUTHOR = "Yuliya Kolesnikova";
    static final List<String> LANGS = List.of("de", "en", "uk");
    static final List<String> UNITS = List.of("C62", "KGM", "TNE", "LTR", "HUR", "DAY", "HAR", "MTK", "LS");

    /** One entry per line: key|de|en|uk */
    static final String TEXTS = """
        app|E-Rechnung|E-Invoice|Е-рахунок
        tagline|XRechnung · B2B Deutschland|XRechnung · B2B Germany|XRechnung · B2B Німеччина
        author|Autorin|Author|Авторка
        credit_txt|XRechnung 3.0 · EN 16931 · Daten bleiben lokal auf diesem Rechner|XRechnung 3.0 · EN 16931 · Data stays local on this computer|XRechnung 3.0 · EN 16931 · Дані зберігаються локально на цьому комп'ютері
        nav_dash|Übersicht|Overview|Огляд
        nav_new|Erstellen|Create|Створити
        nav_docs|Belege|Documents|Документи
        nav_inbox|Empfangen|Receive|Отримати
        nav_settings|Einstellungen|Settings|Налаштування
        t_dash|Übersicht|Overview|Огляд
        t_new|E-Rechnung erstellen|Create e-invoice|Створити е-рахунок
        t_docs|Belege & Archiv|Documents & archive|Документи та архів
        t_inbox|E-Rechnung empfangen|Receive e-invoice|Отримати е-рахунок
        t_settings|Einstellungen|Settings|Налаштування
        cd_27|Noch bis zur E-Rechnungspflicht (01.01.2027)|Time left until mandatory e-invoicing (01.01.2027)|До обов'язкових е-рахунків (01.01.2027) залишилось
        cd_28|Noch bis zur Pflicht für alle Unternehmen (01.01.2028)|Time left until the mandate applies to all businesses (01.01.2028)|До обов'язку для всіх підприємств (01.01.2028) залишилось
        cd_live|Die E-Rechnungspflicht gilt für alle inländischen B2B-Umsätze.|E-invoicing is mandatory for all domestic B2B transactions.|Обов'язок е-рахунків діє для всіх внутрішніх B2B-операцій.
        days|Tage|days|днів
        hours|Std.|hrs|год
        minutes|Min.|min|хв
        seconds|Sek.|sec|сек
        duty_over|Ihr Gesamtumsatz 2026 liegt über 800.000 €: Ab 01.01.2027 müssen Sie Rechnungen an inländische Unternehmen als E-Rechnung ausstellen.|Your total 2026 turnover exceeds €800,000: from 01.01.2027 you must issue invoices to German businesses as e-invoices.|Ваш загальний оборот за 2026 рік перевищує 800 000 €: з 01.01.2027 ви зобов'язані виставляти рахунки німецьким підприємствам як е-рахунки.
        duty_under|Gesamtumsatz 2026 bis 800.000 €: Für Leistungen aus 2027 sind Papier/PDF (mit Zustimmung) noch bis 31.12.2027 erlaubt. Empfangen müssen Sie E-Rechnungen schon jetzt.|Total 2026 turnover up to €800,000: for services in 2027, paper/PDF (with consent) remain allowed until 31.12.2027. You must already be able to receive e-invoices.|Оборот за 2026 рік до 800 000 €: для послуг 2027 року папір/PDF (за згодою отримувача) дозволені до 31.12.2027. Приймати е-рахунки потрібно вже зараз.
        duty_unknown|Tragen Sie in den Einstellungen Ihren Gesamtumsatz 2026 ein, um Ihren Stichtag zu sehen.|Enter your total 2026 turnover in Settings to see your deadline.|Вкажіть у налаштуваннях загальний оборот за 2026 рік, щоб побачити свою дату.
        st_out|Ausgang|Outgoing|Вихідні
        st_in|Eingang|Incoming|Вхідні
        st_vol|Volumen gesamt|Total volume|Загальний обсяг
        st_arch|Archiviert bis|Archived until|Зберігати до
        i1_t|Die XML gewinnt|The XML wins|XML має перевагу
        i1_b|Eine E-Rechnung ist eine strukturierte XML-Datei (XRechnung oder ZUGFeRD). Ein eingebettetes PDF dient nur zum Lesen – weichen beide ab, gilt die XML.|An e-invoice is a structured XML file (XRechnung or ZUGFeRD). An embedded PDF is only for reading – if they disagree, the XML prevails.|Е-рахунок — це структурований XML-файл (XRechnung або ZUGFeRD). Вбудований PDF лише для читання — якщо вони розходяться, діє XML.
        i2_t|8 Jahre unverändert|8 years, unchanged|8 років без змін
        i2_b|Die XML ist das Original und muss acht Jahre unverändert aufbewahrt werden. Diese App speichert für jede Datei einen SHA-256-Fingerabdruck.|The XML is the original and must be kept unchanged for eight years. This app stores a SHA-256 fingerprint for every file.|XML є оригіналом і має зберігатися без змін вісім років. Застосунок зберігає для кожного файлу відбиток SHA-256.
        i3_t|Gutschriften für Höfe|Credit notes for farms|Кредит-ноти для ферм
        i3_b|Höfe werden oft per Gutschrift ihrer Abnehmer bezahlt (Typ 389). Maßgeblich ist der Umsatz des Abnehmers – auch kleine Betriebe erhalten ab Januar XML.|Farms are often paid through credit notes written by their buyers (type 389). The buyer's turnover counts – so even small farms receive XML from January.|Фермам часто платять через кредит-ноти покупців (тип 389). Враховується оборот покупця — тож і малі ферми з січня отримуватимуть XML.
        i4_t|Schluss mit OCR|Goodbye OCR|Без OCR
        i4_b|Statt Summen per OCR und Regex aus PDFs zu kratzen, liegen Beträge, Steuersätze und IBAN strukturiert vor.|Instead of scraping totals from PDFs with OCR and regex, amounts, VAT rates and IBAN arrive as structured data.|Замість видобування сум із PDF через OCR і regex — суми, ставки ПДВ та IBAN надходять у структурованому вигляді.
        recent|Letzte Belege|Recent documents|Останні документи
        none|Noch keine Belege vorhanden.|No documents yet.|Документів ще немає.
        all|Alle anzeigen|Show all|Показати всі
        f_type|Belegart|Document type|Тип документа
        type_380|Rechnung (380)|Invoice (380)|Рахунок (380)
        type_389|Gutschrift / Selbstfakturierung (389)|Self-billed credit note (389)|Кредит-нота / самовиставлення (389)
        type_381|Rechnungskorrektur / Credit Note (381)|Credit note / correction (381)|Коригування / Credit Note (381)
        role_380|Sie sind Verkäufer (Rechnungssteller). Der Partner ist Käufer.|You are the seller (issuer). The partner is the buyer.|Ви — продавець (виставляєте рахунок). Партнер — покупець.
        role_389|Gutschriftsverfahren: Sie stellen als Käufer aus (z. B. Molkerei, Landhandel). Der Partner ist Verkäufer (z. B. Hof) – seine USt-IdNr. und IBAN werden benötigt.|Self-billing: you issue the document as the buyer (e.g. dairy, agricultural trader). The partner is the seller (e.g. farm) – their VAT ID and IBAN are required.|Самовиставлення: ви як покупець (напр. молокозавод) виставляєте документ. Партнер — продавець (напр. ферма): потрібні його USt-IdNr. та IBAN.
        f_partner|Geschäftspartner|Business partner|Бізнес-партнер
        f_addp|+ Partner|+ Partner|+ Партнер
        f_number|Belegnummer|Document number|Номер документа
        f_issue|Rechnungsdatum|Invoice date|Дата рахунку
        f_delivery|Leistungsdatum|Delivery date|Дата поставки
        f_due|Fällig am|Due date|Сплатити до
        f_buyerref|Käuferreferenz / Leitweg-ID|Buyer reference / Leitweg-ID|Референс покупця / Leitweg-ID
        f_note|Bemerkung|Note|Примітка
        lines|Positionen|Line items|Позиції
        l_desc|Beschreibung|Description|Опис
        l_qty|Menge|Quantity|Кількість
        l_unit|Einheit|Unit|Одиниця
        l_price|Einzelpreis €|Unit price €|Ціна €
        l_vat|USt %|VAT %|ПДВ %
        l_net|Netto|Net|Нетто
        add_line|+ Position|+ Line|+ Позиція
        net|Nettobetrag|Net amount|Сума нетто
        vat|USt|VAT|ПДВ
        gross|Gesamtbetrag|Total amount|Загальна сума
        payable|Zahlbetrag|Amount due|До сплати
        on|auf|on|на
        checks|Pflichtangaben-Prüfung|Mandatory fields check|Перевірка обов'язкових даних
        ready|Alle Pflichtangaben vorhanden – bereit zum Senden.|All mandatory fields present – ready to send.|Усі обов'язкові дані є — можна надсилати.
        discard|Verwerfen|Discard|Скасувати
        preview_xml|XML-Vorschau|XML preview|Перегляд XML
        send|Senden|Send|Надіслати
        autosave|Entwurf wird automatisch gespeichert.|Draft is saved automatically.|Чернетка зберігається автоматично.
        v_company|Eigene Firmendaten fehlen (Einstellungen).|Your company data is missing (Settings).|Відсутні дані вашої фірми (Налаштування).
        v_partner|Bitte einen Geschäftspartner wählen.|Please select a business partner.|Оберіть бізнес-партнера.
        v_vat|{n}: gültige USt-IdNr. (DE + 9 Ziffern) fehlt.|{n}: valid VAT ID (DE + 9 digits) missing.|{n}: відсутній дійсний USt-IdNr. (DE + 9 цифр).
        v_iban|{n}: gültige IBAN für die Zahlung fehlt.|{n}: valid IBAN for payment missing.|{n}: відсутній дійсний IBAN для оплати.
        v_email|{n}: E-Mail-Adresse (elektronische Adresse) fehlt.|{n}: email address (electronic address) missing.|{n}: відсутня e-mail адреса (електронна адреса).
        v_phone|{n}: Telefon des Verkäufer-Kontakts fehlt (XRechnung BR-DE-2).|{n}: seller contact phone missing (XRechnung BR-DE-2).|{n}: відсутній телефон контакту продавця (XRechnung BR-DE-2).
        v_addr|{n}: Anschrift (Straße, PLZ, Ort) unvollständig.|{n}: address (street, postcode, city) incomplete.|{n}: адреса (вулиця, індекс, місто) неповна.
        v_number|Belegnummer fehlt.|Document number missing.|Відсутній номер документа.
        v_dup|Belegnummer wurde bereits verwendet.|Document number has already been used.|Цей номер уже використано.
        v_dates|Rechnungs- und Leistungsdatum angeben.|Enter invoice date and delivery date.|Вкажіть дату рахунку та дату поставки.
        v_lines|Mindestens eine vollständige Position erfassen.|Add at least one complete line item.|Додайте хоча б одну повну позицію.
        v_line_inc|Position {i} ist unvollständig oder ungültig.|Line {i} is incomplete or invalid.|Позиція {i} неповна або недійсна.
        sent_toast|Archiviert und E-Mail vorbereitet – bitte die gespeicherte XML anhängen.|Archived and email prepared – please attach the saved XML.|Заархівовано, лист підготовлено — додайте до нього збережений XML.
        tab_out|Ausgang|Outgoing|Вихідні
        tab_in|Eingang|Incoming|Вхідні
        st_sent|gesendet|sent|надіслано
        st_received|empfangen|received|отримано
        retain|Aufbewahren bis|Retain until|Зберігати до
        m_view|Lesbare Ansicht|Readable view|Зручний перегляд
        m_xml|XML (Original)|XML (original)|XML (оригінал)
        m_info|Archiv|Archive|Архів
        m_dl|Original speichern|Save original|Зберегти оригінал
        m_verify|Integrität prüfen|Verify integrity|Перевірити цілісність
        m_print|Drucken|Print|Друк
        m_close|Schließen|Close|Закрити
        verify_ok|Unverändert: Fingerabdruck stimmt überein.|Unchanged: fingerprint matches.|Без змін: відбиток збігається.
        verify_fail|Achtung: Datei wurde verändert!|Warning: file has been modified!|Увага: файл змінено!
        locked|Löschen gesperrt – gesetzliche Aufbewahrung bis {d}.|Deletion locked – statutory retention until {d}.|Видалення заблоковано — обов'язкове зберігання до {d}.
        a_hash|SHA-256-Fingerabdruck|SHA-256 fingerprint|Відбиток SHA-256
        a_stored|Archiviert am|Archived on|Заархівовано
        a_file|Datei|File|Файл
        a_src|Quelle|Source|Джерело
        drop|XML- oder ZUGFeRD-PDF hier ablegen|Drop XML or ZUGFeRD PDF here|Перетягніть сюди XML або ZUGFeRD-PDF
        drop2|oder klicken, um eine Datei zu wählen|or click to choose a file|або натисніть, щоб вибрати файл
        sample|Beispiel: Milchgeld-Gutschrift einer Molkerei laden|Example: load a dairy's milk-payment credit note|Приклад: кредит-нота молокозаводу за молоко
        res|Geprüfte E-Rechnung|Validated e-invoice|Перевірений е-рахунок
        c_lines|Summe der Positionen = Positionssumme im Kopf|Sum of lines = line total in header|Сума позицій = сума позицій у заголовку
        c_tax|Steuerbeträge je Satz korrekt berechnet|VAT amounts per rate calculated correctly|ПДВ за кожною ставкою розраховано правильно
        c_grand|Netto + USt = Gesamtbetrag|Net + VAT = total amount|Нетто + ПДВ = загальна сума
        c_req|Pflichtangaben (Nummer, Datum, Parteien, USt-IdNr.)|Mandatory data (number, date, parties, VAT ID)|Обов'язкові дані (номер, дата, сторони, USt-IdNr.)
        c_prof|Profil XRechnung / EN 16931 erkannt|XRechnung / EN 16931 profile detected|Профіль XRechnung / EN 16931 розпізнано
        c_pdf|XML aus PDF extrahiert – rechtlich maßgeblich ist die XML, nicht die PDF-Ansicht.|XML extracted from PDF – legally, the XML prevails, not the PDF view.|XML видобуто з PDF — юридично діє XML, а не PDF-подання.
        arch_btn|Unverändert archivieren|Archive unchanged|Заархівувати без змін
        archived|Archiviert – Original unverändert gespeichert.|Archived – original stored unchanged.|Заархівовано — оригінал збережено без змін.
        dup|Diese Datei ist bereits archiviert.|This file is already archived.|Цей файл уже в архіві.
        err_noxml|Im PDF wurde keine eingebettete E-Rechnung (XML) gefunden. Ein reines PDF ist keine E-Rechnung.|No embedded e-invoice (XML) found in the PDF. A plain PDF is not an e-invoice.|У PDF не знайдено вбудованого е-рахунку (XML). Звичайний PDF не є е-рахунком.
        err_xml|Datei ist keine gültige XRechnung/ZUGFeRD (CII oder UBL).|File is not a valid XRechnung/ZUGFeRD (CII or UBL).|Файл не є дійсним XRechnung/ZUGFeRD (CII або UBL).
        err_backup|Datei ist keine gültige Datensicherung.|File is not a valid backup.|Файл не є дійсною резервною копією.
        err_file|Datei konnte nicht gelesen oder geschrieben werden.|The file could not be read or written.|Не вдалося прочитати або записати файл.
        company|Eigenes Unternehmen|Your company|Ваше підприємство
        c_name|Firmenname|Company name|Назва фірми
        c_street|Straße & Nr.|Street & no.|Вулиця та №
        c_zip|PLZ|Postcode|Індекс
        c_city|Ort|City|Місто
        c_vat|USt-IdNr.|VAT ID (USt-IdNr.)|USt-IdNr.
        c_taxno|Steuernummer|Tax number|Податковий номер
        c_contact|Ansprechpartner|Contact person|Контактна особа
        c_phone|Telefon|Phone|Телефон
        c_email|E-Mail (Rechnungsadresse)|Email (invoice address)|E-mail (для рахунків)
        c_iban|IBAN|IBAN|IBAN
        c_bic|BIC|BIC|BIC
        c_turn|Gesamtumsatz 2026 (€)|Total turnover 2026 (€)|Загальний оборот 2026 (€)
        ph_turn|z. B. 950000|e.g. 950000|напр. 950000
        partners|Geschäftspartner|Business partners|Бізнес-партнери
        p_new|Neuer Partner|New partner|Новий партнер
        p_edit|Partner bearbeiten|Edit partner|Редагувати партнера
        p_ref|Käuferreferenz (Standard)|Buyer reference (default)|Референс покупця (типовий)
        save|Speichern|Save|Зберегти
        cancel|Abbrechen|Cancel|Скасувати
        edit|Bearbeiten|Edit|Редагувати
        del|Löschen|Delete|Видалити
        backup|Datensicherung|Backup|Резервна копія
        export|Export (JSON)|Export (JSON)|Експорт (JSON)
        import|Import|Import|Імпорт
        import_q|Alle aktuellen Daten durch die Sicherung ersetzen?|Replace all current data with the backup?|Замінити всі поточні дані резервною копією?
        overwrite_q|Datei existiert bereits. Überschreiben?|File already exists. Overwrite?|Файл уже існує. Перезаписати?
        reset|Alles zurücksetzen|Reset everything|Скинути все
        reset_q|Wirklich alle lokalen Daten löschen, auch das Archiv?|Really delete all local data, including the archive?|Справді видалити всі локальні дані, зокрема архів?
        del_q|Partner löschen?|Delete partner?|Видалити партнера?
        storage_note|Hinweis: Der lokale Speicher dieser App ist kein revisionssicheres (GoBD-)Archiv. Speichern Sie die XML-Originale regelmäßig in Ihrem Archivsystem.|Note: this app's local storage is not a GoBD-compliant, audit-proof archive. Save the original XML files to your archive system regularly.|Увага: локальне сховище застосунку не є архівом відповідно до GoBD. Регулярно зберігайте оригінали XML у своїй архівній системі.
        saved|Gespeichert.|Saved.|Збережено.
        imported|Daten importiert.|Data imported.|Дані імпортовано.
        storage_full|Speichern fehlgeschlagen – bitte Daten exportieren.|Saving failed – please export your data.|Не вдалося зберегти — експортуйте дані.
        p_seller|Verkäufer / Leistender|Seller / supplier|Продавець / постачальник
        p_buyer|Käufer / Leistungsempfänger|Buyer / recipient|Покупець / отримувач
        p_date|Datum|Date|Дата
        p_delivery|Leistung|Delivery|Поставка
        p_due|Fällig|Due|Оплата до
        p_vatid|USt-IdNr.|VAT ID|USt-IdNr.
        p_pos|Pos.|#|№
        u_C62|Stück|pcs|шт.
        u_KGM|kg|kg|кг
        u_TNE|t|t|т
        u_LTR|l|l|л
        u_HUR|Std.|hrs|год
        u_DAY|Tag|day|день
        u_HAR|ha|ha|га
        u_MTK|m²|m²|м²
        u_LS|pauschal|lump sum|паушально
        mail_body|Guten Tag,\\n\\nim Anhang erhalten Sie die E-Rechnung {n} als XRechnung (XML).\\n\\nMit freundlichen Grüßen|Hello,\\n\\nplease find attached e-invoice {n} as XRechnung (XML).\\n\\nKind regards|Добрий день,\\n\\nу вкладенні е-рахунок {n} у форматі XRechnung (XML).\\n\\nЗ повагою
        """;

    static final Map<String, String[]> I18N = new LinkedHashMap<>();

    static {
        TEXTS.lines().filter(l -> !l.isBlank()).forEach(l -> {
            String[] p = l.strip().split("\\|", -1);
            I18N.put(p[0], new String[] {p[1], p[2], p[3]});
        });
    }

    static String t(String key, String... kv) {
        String[] v = I18N.get(key);
        if (v == null) {
            return key;
        }
        String r = v[Math.max(0, LANGS.indexOf(s(S, "lang")))].replace("\\n", "\n");
        for (int i = 0; i + 1 < kv.length; i += 2) {
            r = r.replace("{" + kv[i] + "}", kv[i + 1]);
        }
        return r;
    }

    /* ===================== STATE (JSON via underscore-java) ===================== */
    static final Path DIR = Path.of(System.getProperty("user.home"), ".einvoice");
    static final Path FILE = DIR.resolve("state.json");
    static Map<String, Object> S = new LinkedHashMap<>();
    static boolean dirty;
    static Timer saveTimer;

    static Map<String, Object> map(Object... kv) {
        Map<String, Object> r = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            r.put((String) kv[i], kv[i + 1]);
        }
        return r;
    }

    static String s(Map<String, Object> m, String k) {
        Object o = m == null ? null : m.get(k);
        return o == null ? "" : String.valueOf(o);
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> list(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (!(o instanceof List)) {
            o = new ArrayList<Map<String, Object>>();
            m.put(k, o);
        }
        return (List<Map<String, Object>>) o;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> obj(Map<String, Object> m, String k) {
        Object o = m.get(k);
        return o instanceof Map ? (Map<String, Object>) o : null;
    }

    static String uid() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    static Map<String, Object> defaults() {
        List<Map<String, Object>> contacts = new ArrayList<>();
        contacts.add(map("id", uid(), "name", "Molkerei Elbtal eG", "street", "Am Hafen 4", "zip", "01067",
            "city", "Dresden", "country", "DE", "vatId", "DE287654321", "email", "e-rechnung@molkerei-elbtal.de",
            "phone", "+49 351 555 0", "contact", "Buchhaltung", "iban", "DE02 1203 0000 0000 2020 51",
            "bic", "", "buyerRef", "MILCH-2026"));
        contacts.add(map("id", uid(), "name", "Landhandel Weser GmbH", "street", "Speicherstraße 9", "zip", "28195",
            "city", "Bremen", "country", "DE", "vatId", "DE298765432", "email", "invoice@landhandel-weser.de",
            "phone", "+49 421 777 0", "contact", "Einkauf", "iban", "", "bic", "", "buyerRef", ""));
        return map("lang", "de", "view", "dash", "docTab", "out", "seq", 1, "draft", null,
            "company", map("name", "Hofgut Lindenau GbR", "street", "Lindenweg 12", "zip", "04509",
                "city", "Delitzsch", "country", "DE", "vatId", "DE123456789", "taxNo", "", "contact", "Anna Lindner",
                "phone", "+49 34202 1234", "email", "rechnung@hofgut-lindenau.de",
                "iban", "DE89 3704 0044 0532 0130 00", "bic", "", "turnover", ""),
            "contacts", contacts, "docs", new ArrayList<Map<String, Object>>());
    }

    static Map<String, Object> fromJson(String json) {
        Map<String, Object> in = Json.fromJsonMap(json);
        if (!(in.get("company") instanceof Map) || !(in.get("docs") instanceof List)
            || !(in.get("contacts") instanceof List)) {
            throw new IllegalArgumentException("err_backup");
        }
        Map<String, Object> r = defaults();
        r.putAll(in);
        if (!LANGS.contains(s(r, "lang"))) {
            r.put("lang", "de");
        }
        if (!VIEWS.contains(s(r, "view"))) {
            r.put("view", "dash");
        }
        return r;
    }

    static void load() {
        S = defaults();
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            S = fromJson(Files.readString(FILE));
        } catch (Exception e) {
            // Keep the unreadable file instead of overwriting the archive.
            try {
                Files.move(FILE, DIR.resolve("state.unreadable-" + System.currentTimeMillis() + ".json"));
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        }
    }

    static boolean save() {
        try {
            Files.createDirectories(DIR);
            Path tmp = DIR.resolve("state.json.tmp");
            Files.writeString(tmp, Json.toJson(S));
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
            dirty = false;
            return true;
        } catch (IOException e) {
            toast(t("storage_full"), "err");
            return false;
        }
    }

    static void saveSoon() {
        dirty = true;
        if (saveTimer == null) {
            saveTimer = new Timer(500, e -> save());
            saveTimer.setRepeats(false);
        }
        saveTimer.restart();
    }

    /* ===================== HELPERS ===================== */
    static final BigDecimal HUNDRED = new BigDecimal("100");

    static BigDecimal parseNum(Object v) {
        String x = v == null ? "" : String.valueOf(v).replaceAll("[\\s\\u00a0]", "");
        if (x.contains(",")) {
            x = x.replace(".", "").replace(',', '.');
        }
        try {
            return new BigDecimal(x);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static BigDecimal num(Object v) {
        BigDecimal r = parseNum(v);
        return r == null ? BigDecimal.ZERO : r;
    }

    static BigDecimal r2(BigDecimal x) {
        return x.setScale(2, RoundingMode.HALF_UP);
    }

    static String dec(BigDecimal n, int min, int max) {
        BigDecimal r = n.setScale(max, RoundingMode.HALF_UP).stripTrailingZeros();
        return (r.scale() < min ? r.setScale(min) : r).toPlainString();
    }

    static Locale loc() {
        return switch (s(S, "lang")) {
            case "en" -> Locale.UK;
            case "uk" -> Locale.forLanguageTag("uk-UA");
            default -> Locale.GERMANY;
        };
    }

    static String money(BigDecimal v, String cur) {
        NumberFormat f = NumberFormat.getCurrencyInstance(loc());
        try {
            f.setCurrency(Currency.getInstance(cur == null || cur.isEmpty() ? "EUR" : cur));
        } catch (IllegalArgumentException e) {
            f = NumberFormat.getNumberInstance(loc());
        }
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f.format(v);
    }

    static String nfmt(BigDecimal v, int min) {
        NumberFormat f = NumberFormat.getNumberInstance(loc());
        f.setMinimumFractionDigits(min);
        f.setMaximumFractionDigits(4);
        return f.format(v);
    }

    static LocalDate isoDate(String x) {
        try {
            return LocalDate.parse(x);
        } catch (Exception e) {
            return null;
        }
    }

    static String fmtDate(String x) {
        if (x == null || x.isEmpty()) {
            return "–";
        }
        LocalDate d = isoDate(x);
        return d == null ? x : d.format(DateTimeFormatter.ofPattern("en".equals(s(S, "lang")) ? "dd/MM/yyyy" : "dd.MM.yyyy"));
    }

    /** Accepts 31.12.2026, 31/12/2026 and 2026-12-31. */
    static String parseDate(String x) {
        for (String p : new String[] {"d.M.uuuu", "d/M/uuuu", "uuuu-M-d"}) {
            try {
                return LocalDate.parse(x.trim(),
                    DateTimeFormatter.ofPattern(p).withResolverStyle(ResolverStyle.STRICT)).toString();
            } catch (Exception e) {
                // try next pattern
            }
        }
        return "";
    }

    static String fromD8(String x) {
        return x.matches("\\d{8}") ? x.substring(0, 4) + "-" + x.substring(4, 6) + "-" + x.substring(6) : x;
    }

    static String clean(String v) {
        return v.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    static boolean vatOk(String v) {
        return clean(v).matches("DE\\d{9}");
    }

    static boolean ibanOk(String v) {
        String x = clean(v);
        if (!x.matches("[A-Z]{2}\\d{2}[A-Z0-9]{10,30}")) {
            return false;
        }
        int m = 0;
        for (char c : (x.substring(4) + x.substring(0, 4)).toCharArray()) {
            int d = Character.getNumericValue(c);
            m = (m * (d > 9 ? 100 : 10) + d) % 97;
        }
        return m == 1;
    }

    static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String retainUntil(String issueDate) {
        LocalDate d = isoDate(issueDate);
        return ((d == null ? LocalDate.now() : d).getYear() + 8) + "-12-31";
    }

    /* ===================== CALCULATION & XML (XRechnung 3.0, CII) ===================== */
    record Tax(BigDecimal rate, BigDecimal base, BigDecimal amount) { }

    record Totals(BigDecimal net, BigDecimal tax, BigDecimal gross, List<Tax> groups) { }

    static boolean lineOk(Map<String, Object> l) {
        BigDecimal price = parseNum(l.get("price"));
        return !s(l, "name").isBlank() && num(l.get("qty")).signum() > 0 && price != null && price.signum() >= 0;
    }

    static List<Map<String, Object>> validLines(Map<String, Object> d) {
        return list(d, "lines").stream().filter(EInvoiceApp::lineOk).toList();
    }

    static BigDecimal lineNet(Map<String, Object> l) {
        return r2(num(l.get("qty")).multiply(num(l.get("price"))));
    }

    static Totals calc(Map<String, Object> d) {
        Map<BigDecimal, BigDecimal> g = new TreeMap<>(Comparator.reverseOrder());
        BigDecimal net = r2(BigDecimal.ZERO);
        BigDecimal tax = r2(BigDecimal.ZERO);
        for (Map<String, Object> l : validLines(d)) {
            net = net.add(lineNet(l));
            g.merge(num(l.get("vat")), lineNet(l), BigDecimal::add);
        }
        List<Tax> groups = new ArrayList<>();
        for (Map.Entry<BigDecimal, BigDecimal> e : g.entrySet()) {
            BigDecimal a = r2(e.getValue().multiply(e.getKey()).divide(HUNDRED));
            groups.add(new Tax(e.getKey(), e.getValue(), a));
            tax = tax.add(a);
        }
        return new Totals(net, tax, net.add(tax), groups);
    }

    /** Small indenting XML writer. */
    static class Xml {
        final StringBuilder b = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        final Deque<String> stack = new ArrayDeque<>();

        static String esc(String x) {
            return x.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "").replace("&", "&amp;")
                .replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
        }

        Xml open(String... tags) {
            for (String x : tags) {
                b.append("  ".repeat(stack.size())).append('<').append(x).append(">\n");
                stack.push(x.split(" ")[0]);
            }
            return this;
        }

        Xml close(int n) {
            for (int i = 0; i < n; i++) {
                String x = stack.pop();
                b.append("  ".repeat(stack.size())).append("</").append(x).append(">\n");
            }
            return this;
        }

        Xml leaf(String tag, String v) {
            b.append("  ".repeat(stack.size())).append('<').append(tag).append('>').append(esc(v))
                .append("</").append(tag.split(" ")[0]).append(">\n");
            return this;
        }

        Xml date(String tag, String isoDate) {
            return open(tag).leaf("udt:DateTimeString format=\"102\"", isoDate.replace("-", "")).close(1);
        }
    }

    static String or(String a, String b) {
        return a.isBlank() ? b : a;
    }

    static void party(Xml x, String tag, Map<String, Object> p, boolean seller) {
        x.open(tag).leaf("ram:Name", s(p, "name"));
        if (seller) {
            x.open("ram:DefinedTradeContact").leaf("ram:PersonName", or(s(p, "contact"), s(p, "name")))
                .open("ram:TelephoneUniversalCommunication").leaf("ram:CompleteNumber", s(p, "phone")).close(1)
                .open("ram:EmailURIUniversalCommunication").leaf("ram:URIID", s(p, "email")).close(2);
        }
        x.open("ram:PostalTradeAddress").leaf("ram:PostcodeCode", s(p, "zip"));
        if (!s(p, "street").isBlank()) {
            x.leaf("ram:LineOne", s(p, "street"));
        }
        x.leaf("ram:CityName", s(p, "city")).leaf("ram:CountryID", or(s(p, "country"), "DE")).close(1);
        x.open("ram:URIUniversalCommunication").leaf("ram:URIID schemeID=\"EM\"", s(p, "email")).close(1);
        if (!s(p, "vatId").isBlank()) {
            x.open("ram:SpecifiedTaxRegistration").leaf("ram:ID schemeID=\"VA\"", clean(s(p, "vatId"))).close(1);
        }
        if (seller && !s(p, "taxNo").isBlank()) {
            x.open("ram:SpecifiedTaxRegistration").leaf("ram:ID schemeID=\"FC\"", s(p, "taxNo")).close(1);
        }
        x.close(1);
    }

    static String genCII(Map<String, Object> d, Map<String, Object> seller, Map<String, Object> buyer, List<String> notes) {
        Totals tot = calc(d);
        Xml x = new Xml();
        String un = "urn:un:unece:uncefact:data:standard:";
        x.open("rsm:CrossIndustryInvoice xmlns:rsm=\"" + un + "CrossIndustryInvoice:100\" xmlns:ram=\"" + un
            + "ReusableAggregateBusinessInformationEntity:100\" xmlns:qdt=\"" + un
            + "QualifiedDataType:100\" xmlns:udt=\"" + un + "UnqualifiedDataType:100\"");
        x.open("rsm:ExchangedDocumentContext", "ram:BusinessProcessSpecifiedDocumentContextParameter")
            .leaf("ram:ID", "urn:fdc:peppol.eu:2017:poacc:billing:01:1.0").close(1)
            .open("ram:GuidelineSpecifiedDocumentContextParameter")
            .leaf("ram:ID", "urn:cen.eu:en16931:2017#compliant#urn:xeinkauf.de:kosit:xrechnung_3.0").close(2);
        x.open("rsm:ExchangedDocument").leaf("ram:ID", s(d, "number")).leaf("ram:TypeCode", s(d, "type"))
            .date("ram:IssueDateTime", s(d, "issueDate"));
        for (String n : notes) {
            x.open("ram:IncludedNote").leaf("ram:Content", n).close(1);
        }
        x.close(1).open("rsm:SupplyChainTradeTransaction");
        int i = 0;
        for (Map<String, Object> l : validLines(d)) {
            BigDecimal rate = num(l.get("vat"));
            x.open("ram:IncludedSupplyChainTradeLineItem", "ram:AssociatedDocumentLineDocument")
                .leaf("ram:LineID", String.valueOf(++i)).close(1)
                .open("ram:SpecifiedTradeProduct").leaf("ram:Name", s(l, "name")).close(1)
                .open("ram:SpecifiedLineTradeAgreement", "ram:NetPriceProductTradePrice")
                .leaf("ram:ChargeAmount", dec(num(l.get("price")), 2, 4)).close(2)
                .open("ram:SpecifiedLineTradeDelivery")
                .leaf("ram:BilledQuantity unitCode=\"" + Xml.esc(or(s(l, "unit"), "C62")) + "\"", dec(num(l.get("qty")), 0, 4)).close(1)
                .open("ram:SpecifiedLineTradeSettlement", "ram:ApplicableTradeTax").leaf("ram:TypeCode", "VAT")
                .leaf("ram:CategoryCode", rate.signum() > 0 ? "S" : "E")
                .leaf("ram:RateApplicablePercent", dec(rate, 0, 2)).close(1)
                .open("ram:SpecifiedTradeSettlementLineMonetarySummation")
                .leaf("ram:LineTotalAmount", lineNet(l).toPlainString()).close(3);
        }
        x.open("ram:ApplicableHeaderTradeAgreement").leaf("ram:BuyerReference", or(s(d, "buyerRef"), s(d, "number")));
        party(x, "ram:SellerTradeParty", seller, true);
        party(x, "ram:BuyerTradeParty", buyer, false);
        x.close(1).open("ram:ApplicableHeaderTradeDelivery", "ram:ActualDeliverySupplyChainEvent")
            .date("ram:OccurrenceDateTime", or(s(d, "deliveryDate"), s(d, "issueDate"))).close(2);
        x.open("ram:ApplicableHeaderTradeSettlement").leaf("ram:PaymentReference", s(d, "number"))
            .leaf("ram:InvoiceCurrencyCode", "EUR")
            .open("ram:SpecifiedTradeSettlementPaymentMeans").leaf("ram:TypeCode", "58")
            .open("ram:PayeePartyCreditorFinancialAccount").leaf("ram:IBANID", clean(s(seller, "iban")))
            .leaf("ram:AccountName", s(seller, "name")).close(1);
        if (!s(seller, "bic").isBlank()) {
            x.open("ram:PayeeSpecifiedCreditorFinancialInstitution").leaf("ram:BICID", clean(s(seller, "bic"))).close(1);
        }
        x.close(1);
        for (Tax g : tot.groups()) {
            x.open("ram:ApplicableTradeTax").leaf("ram:CalculatedAmount", g.amount().toPlainString()).leaf("ram:TypeCode", "VAT");
            if (g.rate().signum() <= 0) {
                x.leaf("ram:ExemptionReason", "Steuerbefreit");
            }
            x.leaf("ram:BasisAmount", g.base().toPlainString())
                .leaf("ram:CategoryCode", g.rate().signum() > 0 ? "S" : "E")
                .leaf("ram:RateApplicablePercent", dec(g.rate(), 0, 2)).close(1);
        }
        LocalDate due = isoDate(s(d, "dueDate"));
        x.open("ram:SpecifiedTradePaymentTerms").leaf("ram:Description", due == null ? "Zahlbar sofort ohne Abzug."
            : "Zahlbar bis " + due.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) + " ohne Abzug.");
        if (due != null) {
            x.date("ram:DueDateDateTime", due.toString());
        }
        x.close(1).open("ram:SpecifiedTradeSettlementHeaderMonetarySummation")
            .leaf("ram:LineTotalAmount", tot.net().toPlainString())
            .leaf("ram:TaxBasisTotalAmount", tot.net().toPlainString())
            .leaf("ram:TaxTotalAmount currencyID=\"EUR\"", tot.tax().toPlainString())
            .leaf("ram:GrandTotalAmount", tot.gross().toPlainString())
            .leaf("ram:DuePayableAmount", tot.gross().toPlainString());
        x.close(x.stack.size());
        return x.b.toString();
    }

    /* ===================== PARSER (CII + UBL) ===================== */
    record InvLine(String name, BigDecimal qty, String unit, BigDecimal price, BigDecimal vat, BigDecimal net) { }

    static class Inv {
        String format, profile, number, type, issueDate, deliveryDate, dueDate, currency, iban;
        List<String> notes = new ArrayList<>();
        Map<String, Object> seller, buyer;
        List<InvLine> lines = new ArrayList<>();
        List<Tax> taxes = new ArrayList<>();
        BigDecimal lineTotal, taxBasis, tax, grand, payable;
    }

    static List<Element> children(Element e, String name) {
        List<Element> r = new ArrayList<>();
        for (Node n = e == null ? null : e.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element c && name.equals(c.getLocalName())) {
                r.add(c);
            }
        }
        return r;
    }

    static Element ch(Element e, String... path) {
        for (String p : path) {
            List<Element> c = children(e, p);
            if (c.isEmpty()) {
                return null;
            }
            e = c.get(0);
        }
        return e;
    }

    static Element deep(Element e, String name) {
        if (e == null) {
            return null;
        }
        NodeList l = e.getElementsByTagNameNS("*", name);
        return l.getLength() == 0 ? null : (Element) l.item(0);
    }

    static String tx(Element e) {
        return e == null ? "" : e.getTextContent().trim();
    }

    static BigDecimal fl(Element e) {
        try {
            return new BigDecimal(tx(e));
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    static Map<String, Object> ciiParty(Element p) {
        Element a = ch(p, "PostalTradeAddress");
        String vat = "";
        for (Element r : children(p, "SpecifiedTaxRegistration")) {
            Element id = ch(r, "ID");
            if (id != null && "VA".equals(id.getAttribute("schemeID"))) {
                vat = tx(id);
            }
        }
        return map("name", tx(ch(p, "Name")), "street", tx(ch(a, "LineOne")), "zip", tx(ch(a, "PostcodeCode")),
            "city", tx(ch(a, "CityName")), "country", tx(ch(a, "CountryID")), "vatId", vat,
            "email", tx(ch(p, "URIUniversalCommunication", "URIID")));
    }

    static Map<String, Object> ublParty(Element w) {
        Element p = ch(w, "Party");
        Element a = ch(p, "PostalAddress");
        return map("name", or(tx(ch(p, "PartyLegalEntity", "RegistrationName")), tx(ch(p, "PartyName", "Name"))),
            "street", tx(ch(a, "StreetName")), "zip", tx(ch(a, "PostalZone")), "city", tx(ch(a, "CityName")),
            "country", tx(ch(a, "Country", "IdentificationCode")), "vatId", tx(ch(p, "PartyTaxScheme", "CompanyID")),
            "email", tx(ch(p, "EndpointID")));
    }

    static Inv parseXml(String xml) {
        Element root;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            DocumentBuilder b = f.newDocumentBuilder();
            b.setErrorHandler(new DefaultHandler());
            root = b.parse(new InputSource(new StringReader(xml))).getDocumentElement();
        } catch (Exception e) {
            throw new IllegalArgumentException("err_xml");
        }
        return switch (String.valueOf(root.getLocalName())) {
            case "CrossIndustryInvoice" -> parseCii(root);
            case "Invoice" -> parseUbl(root, false);
            case "CreditNote" -> parseUbl(root, true);
            default -> throw new IllegalArgumentException("err_xml");
        };
    }

    static Inv parseCii(Element r) {
        Element ed = ch(r, "ExchangedDocument");
        Element tr = ch(r, "SupplyChainTradeTransaction");
        Element ag = ch(tr, "ApplicableHeaderTradeAgreement");
        Element st = ch(tr, "ApplicableHeaderTradeSettlement");
        Element dl = ch(tr, "ApplicableHeaderTradeDelivery");
        Element sum = ch(st, "SpecifiedTradeSettlementHeaderMonetarySummation");
        Inv v = new Inv();
        v.format = "UN/CEFACT CII";
        v.profile = tx(ch(r, "ExchangedDocumentContext", "GuidelineSpecifiedDocumentContextParameter", "ID"));
        v.number = tx(ch(ed, "ID"));
        v.type = tx(ch(ed, "TypeCode"));
        v.issueDate = fromD8(tx(deep(ch(ed, "IssueDateTime"), "DateTimeString")));
        v.deliveryDate = fromD8(tx(deep(dl, "DateTimeString")));
        v.dueDate = fromD8(tx(deep(ch(st, "SpecifiedTradePaymentTerms", "DueDateDateTime"), "DateTimeString")));
        v.currency = or(tx(ch(st, "InvoiceCurrencyCode")), "EUR");
        v.iban = tx(deep(st, "IBANID"));
        for (Element n : children(ed, "IncludedNote")) {
            if (!tx(ch(n, "Content")).isEmpty()) {
                v.notes.add(tx(ch(n, "Content")));
            }
        }
        v.seller = ciiParty(ch(ag, "SellerTradeParty"));
        v.buyer = ciiParty(ch(ag, "BuyerTradeParty"));
        for (Element li : children(tr, "IncludedSupplyChainTradeLineItem")) {
            Element q = deep(li, "BilledQuantity");
            Element ls = ch(li, "SpecifiedLineTradeSettlement");
            v.lines.add(new InvLine(tx(ch(li, "SpecifiedTradeProduct", "Name")), fl(q),
                q == null ? "" : q.getAttribute("unitCode"),
                fl(ch(li, "SpecifiedLineTradeAgreement", "NetPriceProductTradePrice", "ChargeAmount")),
                fl(deep(ls, "RateApplicablePercent")), fl(deep(ls, "LineTotalAmount"))));
        }
        for (Element x : children(st, "ApplicableTradeTax")) {
            v.taxes.add(new Tax(fl(ch(x, "RateApplicablePercent")), fl(ch(x, "BasisAmount")), fl(ch(x, "CalculatedAmount"))));
        }
        v.lineTotal = fl(ch(sum, "LineTotalAmount"));
        v.taxBasis = fl(ch(sum, "TaxBasisTotalAmount"));
        v.tax = fl(ch(sum, "TaxTotalAmount"));
        v.grand = fl(ch(sum, "GrandTotalAmount"));
        v.payable = fl(ch(sum, "DuePayableAmount"));
        return v;
    }

    static Inv parseUbl(Element r, boolean credit) {
        Element mt = ch(r, "LegalMonetaryTotal");
        Element tt = ch(r, "TaxTotal");
        Inv v = new Inv();
        v.format = "OASIS UBL 2.1";
        v.profile = tx(ch(r, "CustomizationID"));
        v.number = tx(ch(r, "ID"));
        v.type = tx(ch(r, credit ? "CreditNoteTypeCode" : "InvoiceTypeCode"));
        v.issueDate = tx(ch(r, "IssueDate"));
        v.deliveryDate = tx(ch(r, "Delivery", "ActualDeliveryDate"));
        v.dueDate = or(tx(ch(r, "DueDate")), tx(ch(r, "PaymentMeans", "PaymentDueDate")));
        v.currency = or(tx(ch(r, "DocumentCurrencyCode")), "EUR");
        v.iban = tx(ch(r, "PaymentMeans", "PayeeFinancialAccount", "ID"));
        children(r, "Note").forEach(n -> v.notes.add(tx(n)));
        v.seller = ublParty(ch(r, "AccountingSupplierParty"));
        v.buyer = ublParty(ch(r, "AccountingCustomerParty"));
        for (Element li : children(r, credit ? "CreditNoteLine" : "InvoiceLine")) {
            Element q = ch(li, credit ? "CreditedQuantity" : "InvoicedQuantity");
            v.lines.add(new InvLine(tx(ch(li, "Item", "Name")), fl(q), q == null ? "" : q.getAttribute("unitCode"),
                fl(ch(li, "Price", "PriceAmount")), fl(ch(li, "Item", "ClassifiedTaxCategory", "Percent")),
                fl(ch(li, "LineExtensionAmount"))));
        }
        for (Element x : children(tt, "TaxSubtotal")) {
            v.taxes.add(new Tax(fl(ch(x, "TaxCategory", "Percent")), fl(ch(x, "TaxableAmount")), fl(ch(x, "TaxAmount"))));
        }
        v.lineTotal = fl(ch(mt, "LineExtensionAmount"));
        v.taxBasis = fl(ch(mt, "TaxExclusiveAmount"));
        v.tax = fl(ch(tt, "TaxAmount"));
        v.grand = fl(ch(mt, "TaxInclusiveAmount"));
        v.payable = fl(ch(mt, "PayableAmount"));
        return v;
    }

    record Check(boolean ok, String msg) { }

    static boolean eq(BigDecimal a, BigDecimal b) {
        return a.subtract(b).abs().compareTo(new BigDecimal("0.015")) < 0;
    }

    static List<Check> checkParsed(Inv p) {
        BigDecimal lines = BigDecimal.ZERO;
        for (InvLine l : p.lines) {
            lines = lines.add(l.net());
        }
        BigDecimal tax = BigDecimal.ZERO;
        boolean taxOk = !p.taxes.isEmpty();
        for (Tax x : p.taxes) {
            tax = tax.add(x.amount());
            taxOk &= eq(r2(x.base().multiply(x.rate()).divide(HUNDRED)), x.amount());
        }
        boolean req = !p.number.isEmpty() && !p.issueDate.isEmpty() && !s(p.seller, "name").isEmpty()
            && !s(p.buyer, "name").isEmpty() && !s(p.seller, "vatId").isEmpty();
        boolean prof = Pattern.compile("xrechnung|en16931|factur-x|zugferd", Pattern.CASE_INSENSITIVE).matcher(p.profile).find();
        return List.of(
            new Check(eq(lines, p.lineTotal), t("c_lines") + " (" + money(lines, p.currency) + ")"),
            new Check(taxOk && eq(tax, p.tax), t("c_tax")),
            new Check(eq(p.taxBasis.add(p.tax), p.grand), t("c_grand")),
            new Check(req, t("c_req")),
            new Check(prof, t("c_prof") + (p.profile.isEmpty() ? ""
                : " · " + p.profile.substring(p.profile.lastIndexOf('#') + 1))));
    }

    /* ---------- ZUGFeRD / Factur-X: embedded XML in PDF streams ---------- */
    static final Pattern STREAM = Pattern.compile("(?<!end)stream\\r?\\n");
    static final Pattern IS_INVOICE = Pattern.compile(
        "CrossIndustryInvoice|urn:oasis:names:specification:ubl:schema:xsd:(Invoice|CreditNote)-2");

    static byte[] inflate(byte[] b, int off, int len) {
        Inflater inf = new Inflater();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        try {
            inf.setInput(b, off, len);
            while (!inf.finished() && out.size() < 50_000_000) {
                int n = inf.inflate(buf);
                if (n == 0) {
                    break;
                }
                out.write(buf, 0, n);
            }
        } catch (java.util.zip.DataFormatException e) {
            // Use whatever could be decoded.
        } finally {
            inf.end();
        }
        return out.toByteArray();
    }

    static String xmlFromPdf(byte[] bytes) {
        String pdf = new String(bytes, StandardCharsets.ISO_8859_1);
        Matcher m = STREAM.matcher(pdf);
        int pos = 0;
        while (m.find(pos)) {
            int start = m.end();
            int end = pdf.indexOf("endstream", start);
            if (end < 0) {
                return null;
            }
            String dict = pdf.substring(Math.max(0, pdf.lastIndexOf("obj", m.start())), m.start());
            byte[] data = null;
            if (dict.contains("FlateDecode")) {
                data = inflate(bytes, start, end - start);
            } else if (!dict.contains("Filter")) {
                data = Arrays.copyOfRange(bytes, start, end);
            }
            if (data != null) {
                String text = decodeXml(data);
                if (IS_INVOICE.matcher(text).find() && text.indexOf('<') >= 0) {
                    return text.substring(text.indexOf('<')).trim();
                }
            }
            pos = end;
        }
        return null;
    }

    static String decodeXml(byte[] b) {
        Charset cs = StandardCharsets.UTF_8;
        String head = new String(b, 0, Math.min(b.length, 200), StandardCharsets.ISO_8859_1);
        Matcher m = Pattern.compile("<\\?xml[^>]*encoding=[\"']([\\w.-]+)[\"']").matcher(head);
        if (m.find()) {
            try {
                cs = Charset.forName(m.group(1));
            } catch (IllegalArgumentException e) {
                // Keep UTF-8.
            }
        }
        String x = new String(b, cs);
        return x.startsWith("\uFEFF") ? x.substring(1) : x;
    }

    /* ===================== UI TOOLKIT ===================== */
    static final Color BG = new Color(0xf3f1ea), INK = new Color(0x15202b), MUTED = new Color(0x5d6872),
        LINE = new Color(0xe4e0d4), BRAND = new Color(0x0f5c57), BRAND2 = new Color(0x0b3f3c),
        BRAND_SOFT = new Color(0xe3f0ee), ACCENT = new Color(0xe0a526), ACCENT_SOFT = new Color(0xfbf1d9),
        OK = new Color(0x1f8a4c), OK_SOFT = new Color(0xe2f4e9), ERR = new Color(0xc0392b), PALE = new Color(0xf7f5ef);

    static Font font(int size, int style) {
        return new Font(Font.SANS_SERIF, style, size);
    }

    static Graphics2D g2(Graphics g) {
        Graphics2D r = (Graphics2D) g.create();
        r.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        r.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return r;
    }

    /** Height of a component for a given width. */
    static int hfw(Component c, int w) {
        if (c instanceof Wrap x) {
            return x.heightFor(w);
        }
        if (c instanceof Container k && k.getLayout() instanceof Grid g) {
            return g.arrange(k, w, false);
        }
        return c.getPreferredSize().height;
    }

    /**
     * Width-aware grid. Positive weights share free space, negative weights are fixed pixel widths.
     * With min > 0 the number of equal columns shrinks when there is not enough room.
     */
    static class Grid implements LayoutManager {
        final int gap;
        final int min;
        final double[] weights;

        Grid(int gap, int min, double... weights) {
            this.gap = gap;
            this.min = min;
            this.weights = weights;
        }

        int arrange(Container p, int w, boolean apply) {
            Insets in = p.getInsets();
            int iw = w - in.left - in.right;
            double[] ws = weights;
            if (min > 0) {
                ws = new double[Math.max(1, Math.min(weights.length, (iw + gap) / (min + gap)))];
                Arrays.fill(ws, 1);
            }
            int n = ws.length;
            double fixed = 0;
            double sum = 0;
            for (double x : ws) {
                if (x < 0) {
                    fixed -= x;
                } else {
                    sum += x;
                }
            }
            double free = Math.max(0, iw - gap * (n - 1) - fixed);
            int[] cw = new int[n];
            for (int i = 0; i < n; i++) {
                cw[i] = (int) (ws[i] < 0 ? -ws[i] : free * ws[i] / sum);
            }
            Component[] cs = p.getComponents();
            int y = in.top;
            for (int i = 0; i < cs.length; i += n) {
                int rh = 0;
                for (int j = 0; j < n && i + j < cs.length; j++) {
                    rh = Math.max(rh, hfw(cs[i + j], cw[j]));
                }
                if (apply) {
                    int x = in.left;
                    for (int j = 0; j < n && i + j < cs.length; j++) {
                        cs[i + j].setBounds(x, y, cw[j], rh);
                        x += cw[j] + gap;
                    }
                }
                y += rh + gap;
            }
            return y - (cs.length > 0 ? gap : 0) + in.bottom;
        }

        @Override public void layoutContainer(Container p) {
            arrange(p, p.getWidth(), true);
        }

        @Override public Dimension preferredLayoutSize(Container p) {
            int w = p.getWidth() > 0 ? p.getWidth() : 800;
            return new Dimension(w, arrange(p, w, false));
        }

        @Override public Dimension minimumLayoutSize(Container p) {
            return new Dimension(50, 20);
        }

        @Override public void addLayoutComponent(String name, Component c) { }

        @Override public void removeLayoutComponent(Component c) { }
    }

    static Grid vbox(int gap) {
        return new Grid(gap, 0, 1);
    }

    static JPanel box(LayoutManager l, Component... cs) {
        JPanel p = new JPanel(l);
        p.setOpaque(false);
        for (Component c : cs) {
            p.add(c);
        }
        return p;
    }

    static JPanel flow(int align, Component... cs) {
        return box(new FlowLayout(align, 8, 0), cs);
    }

    /** Word-wrapping text. */
    static class Wrap extends JComponent {
        String text;
        final int align;

        Wrap(String text, Font f, Color c, int align) {
            this.text = text;
            this.align = align;
            setFont(f);
            setForeground(c);
        }

        List<String> lines(int w) {
            FontMetrics fm = getFontMetrics(getFont());
            List<String> r = new ArrayList<>();
            for (String para : text.split("\n", -1)) {
                String cur = "";
                for (String word : para.split(" ")) {
                    String cand = cur.isEmpty() ? word : cur + " " + word;
                    if (fm.stringWidth(cand) <= w) {
                        cur = cand;
                        continue;
                    }
                    if (!cur.isEmpty()) {
                        r.add(cur);
                    }
                    while (word.length() > 1 && fm.stringWidth(word) > w) {
                        int n = 1;
                        while (n < word.length() - 1 && fm.stringWidth(word.substring(0, n + 1)) <= w) {
                            n++;
                        }
                        r.add(word.substring(0, n));
                        word = word.substring(n);
                    }
                    cur = word;
                }
                r.add(cur);
            }
            return r;
        }

        int heightFor(int w) {
            Insets in = getInsets();
            return lines(Math.max(10, w - in.left - in.right)).size() * getFontMetrics(getFont()).getHeight()
                + in.top + in.bottom;
        }

        @Override public Dimension getPreferredSize() {
            Insets in = getInsets();
            int w = 0;
            for (String l : text.split("\n")) {
                w = Math.max(w, getFontMetrics(getFont()).stringWidth(l));
            }
            w += in.left + in.right + 1;
            return new Dimension(w, heightFor(w));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D q = g2(g);
            Insets in = getInsets();
            int w = Math.max(10, getWidth() - in.left - in.right);
            FontMetrics fm = getFontMetrics(getFont());
            q.setFont(getFont());
            q.setColor(getForeground());
            int y = in.top + fm.getAscent();
            for (String l : lines(w)) {
                int dx = align == SwingConstants.RIGHT ? w - fm.stringWidth(l)
                    : align == SwingConstants.CENTER ? (w - fm.stringWidth(l)) / 2 : 0;
                q.drawString(l, in.left + dx, y);
                y += fm.getHeight();
            }
            q.dispose();
        }
    }

    static Wrap text(String x, int size, int style, Color c) {
        return new Wrap(x, font(size, style), c, SwingConstants.LEFT);
    }

    static Wrap text(String x) {
        return text(x, 14, Font.PLAIN, INK);
    }

    static Wrap muted(String x) {
        return text(x, 13, Font.PLAIN, MUTED);
    }

    static Wrap heading(String x) {
        return text(x, 17, Font.BOLD, INK);
    }

    static Wrap right(String x, int style, Color c) {
        return new Wrap(x, font(13, style), c, SwingConstants.RIGHT);
    }

    /** Rounded panel. */
    static class Card extends JPanel {
        final Color fill;
        final Color line;

        Card(LayoutManager l, Color fill, Color line, int pad, Component... cs) {
            super(l);
            this.fill = fill;
            this.line = line;
            setOpaque(false);
            setBorder(new EmptyBorder(pad, pad, pad, pad));
            for (Component c : cs) {
                add(c);
            }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D q = g2(g);
            RoundRectangle2D r = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 18, 18);
            q.setColor(fill);
            q.fill(r);
            if (line != null) {
                q.setColor(line);
                q.draw(r);
            }
            q.dispose();
        }
    }

    static Card card(Component... cs) {
        return new Card(vbox(12), Color.WHITE, LINE, 18, cs);
    }

    static Card hint(String x) {
        return new Card(vbox(0), BRAND_SOFT, null, 10, text(x, 13, Font.PLAIN, BRAND2));
    }

    /** Small rounded label used for badges and icon tiles. */
    static class Tile extends JLabel {
        final Color fill;

        Tile(String x, Icon icon, Color fg, Color fill, int size) {
            super(x, icon, SwingConstants.CENTER);
            this.fill = fill;
            setFont(font(size, Font.BOLD));
            setForeground(fg);
            setBorder(new EmptyBorder(2, 8, 2, 8));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D q = g2(g);
            q.setColor(fill);
            q.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
            q.dispose();
            super.paintComponent(g);
        }
    }

    static class RButton extends JButton {
        Color fill;
        Color line;

        RButton(String x, Icon icon, Color fg, Color fill, Color line, Runnable r) {
            super(x, icon);
            this.fill = fill;
            this.line = line;
            setUI(new BasicButtonUI());
            setContentAreaFilled(false);
            setBorderPainted(true);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setForeground(fg);
            setFont(font(14, Font.BOLD));
            setIconTextGap(8);
            setBorder(new EmptyBorder(9, 14, 9, 14));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e -> r.run());
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D q = g2(g);
            if (fill != null) {
                q.setColor(fill);
                q.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            }
            if (getModel().isRollover()) {
                q.setColor(new Color(128, 160, 155, 45));
                q.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            }
            Color border = isFocusOwner() ? ACCENT : line;
            if (border != null) {
                q.setColor(border);
                q.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
            }
            q.dispose();
            super.paintComponent(g);
        }
    }

    static RButton btn(String x, String kind, Runnable r) {
        return switch (kind) {
            case "pri" -> new RButton(x, null, Color.WHITE, BRAND, BRAND, r);
            case "gold" -> new RButton(x, null, new Color(0x2b1d00), ACCENT, ACCENT, r);
            case "danger" -> new RButton(x, null, ERR, Color.WHITE, LINE, r);
            default -> new RButton(x, null, INK, Color.WHITE, LINE, r);
        };
    }

    static JTextField input(String value, Consumer<String> on) {
        JTextField f = new JTextField(value);
        f.setFont(font(14, Font.PLAIN));
        f.setForeground(INK);
        f.setCaretColor(INK);
        f.setBackground(Color.WHITE);
        f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(8, 9, 8, 9)));
        f.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) {
                on.accept(f.getText());
            }

            @Override public void removeUpdate(DocumentEvent e) {
                on.accept(f.getText());
            }

            @Override public void changedUpdate(DocumentEvent e) { }
        });
        return f;
    }

    record Choice(String key, String label) {
        @Override public String toString() {
            return label;
        }
    }

    static JComboBox<Choice> combo(List<Choice> items, String selected, Consumer<String> on) {
        JComboBox<Choice> c = new JComboBox<>(items.toArray(new Choice[0]));
        c.setFont(font(14, Font.PLAIN));
        for (Choice i : items) {
            if (i.key().equals(selected)) {
                c.setSelectedItem(i);
            }
        }
        c.addActionListener(e -> {
            if (c.getSelectedItem() instanceof Choice x) {
                on.accept(x.key());
            }
        });
        return c;
    }

    static JPanel field(String label, JComponent c) {
        return box(vbox(5), text(label, 12, Font.BOLD, MUTED), c);
    }

    /** Scrollable page that always follows the viewport width. */
    static class Page extends JPanel implements Scrollable {
        Page(Component... cs) {
            super(vbox(16));
            setBackground(BG);
            setBorder(new EmptyBorder(6, 26, 26, 22));
            for (Component c : cs) {
                add(c);
            }
        }

        @Override public Dimension getPreferredSize() {
            int w = getParent() instanceof JViewport v && v.getWidth() > 0 ? v.getWidth() : 900;
            return new Dimension(w, hfw(this, w));
        }

        @Override public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 18;
        }

        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return Math.max(18, r.height - 40);
        }

        @Override public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    static JScrollPane scroller(Component c) {
        JScrollPane p = new JScrollPane(c, ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        p.setBorder(null);
        p.getViewport().setBackground(BG);
        p.getVerticalScrollBar().setUnitIncrement(18);
        return p;
    }

    /** Vector icons drawn on a 24x24 canvas. */
    static Icon icon(String name, int size, Color color) {
        return new Icon() {
            @Override public int getIconWidth() {
                return size;
            }

            @Override public int getIconHeight() {
                return size;
            }

            @Override public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D q = g2(g);
                q.translate(x, y);
                q.scale(size / 24.0, size / 24.0);
                q.setColor(color);
                q.setStroke(new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                switch (name) {
                    case "dash" -> {
                        q.fillRect(3, 3, 8, 10);
                        q.fillRect(3, 15, 8, 6);
                        q.fillRect(13, 3, 8, 6);
                        q.fillRect(13, 11, 8, 10);
                    }
                    case "new" -> {
                        q.drawRoundRect(4, 3, 16, 18, 3, 3);
                        q.drawLine(12, 8, 12, 16);
                        q.drawLine(8, 12, 16, 12);
                    }
                    case "docs" -> {
                        q.drawRoundRect(3, 7, 18, 12, 3, 3);
                        q.drawLine(4, 5, 10, 5);
                    }
                    case "inbox" -> {
                        q.drawRoundRect(3, 3, 18, 18, 3, 3);
                        q.drawLine(12, 6, 12, 14);
                        q.drawLine(8, 11, 12, 15);
                        q.drawLine(16, 11, 12, 15);
                    }
                    case "settings" -> {
                        for (int i = 0; i < 3; i++) {
                            q.drawLine(3, 6 + i * 6, 21, 6 + i * 6);
                            q.fillOval(i == 1 ? 6 : 14, 3 + i * 6, 6, 6);
                        }
                    }
                    case "send" -> {
                        Path2D p = new Path2D.Double();
                        p.moveTo(2, 21);
                        p.lineTo(23, 12);
                        p.lineTo(2, 3);
                        p.lineTo(6, 12);
                        p.closePath();
                        q.fill(p);
                    }
                    case "lock" -> {
                        q.fillRoundRect(4, 10, 16, 11, 3, 3);
                        q.drawArc(8, 3, 8, 12, 0, 180);
                    }
                    case "euro" -> {
                        q.setFont(font(22, Font.BOLD));
                        q.drawString("€", 5, 20);
                    }
                    default -> { // logo
                        q.setColor(ACCENT);
                        q.fillRoundRect(0, 0, 24, 24, 9, 9);
                        q.setColor(Color.WHITE);
                        q.fillRoundRect(6, 4, 12, 16, 2, 2);
                        q.setColor(BRAND2);
                        q.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        q.drawPolyline(new int[] {10, 8, 10}, new int[] {10, 12, 14}, 3);
                        q.drawPolyline(new int[] {14, 16, 14}, new int[] {10, 12, 14}, 3);
                    }
                }
                q.dispose();
            }
        };
    }

    /* ===================== MAIN WINDOW ===================== */
    static final List<String> VIEWS = List.of("dash", "new", "docs", "inbox", "settings");
    static JFrame frame;
    static JDialog dialog;
    static JPanel nav;
    static JPanel header;
    static JPanel footer;
    static JScrollPane scroll;
    static Card toastCard;
    static Timer toastTimer;

    static void toast(String msg, String kind) {
        RootPaneContainer host = dialog != null && dialog.isShowing() ? dialog : frame;
        if (host == null) {
            return;
        }
        hideToast();
        JLayeredPane lp = host.getLayeredPane();
        Color c = "err".equals(kind) ? ERR : "ok".equals(kind) ? OK : INK;
        Wrap label = text(msg, 14, Font.BOLD, Color.WHITE);
        toastCard = new Card(vbox(0), c, null, 13, label);
        int w = Math.min(Math.min(560, lp.getWidth() - 40), label.getPreferredSize().width + 28);
        int h = hfw(toastCard, w);
        toastCard.setBounds((lp.getWidth() - w) / 2, lp.getHeight() - h - 28, w, h);
        lp.add(toastCard, JLayeredPane.POPUP_LAYER);
        toastCard.doLayout();
        toastCard.repaint();
        toastTimer = new Timer(3600, e -> hideToast());
        toastTimer.setRepeats(false);
        toastTimer.start();
    }

    static void hideToast() {
        if (toastTimer != null) {
            toastTimer.stop();
        }
        if (toastCard != null && toastCard.getParent() != null) {
            Container p = toastCard.getParent();
            p.remove(toastCard);
            p.repaint();
        }
        toastCard = null;
    }

    static boolean confirm(String msg) {
        return JOptionPane.showConfirmDialog(dialog != null && dialog.isShowing() ? dialog : frame, msg, t("app"),
            JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    static void go(String view) {
        S.put("view", view);
        saveSoon();
        render();
        SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(0));
    }

    static void render() {
        String view = s(S, "view");
        frame.setTitle(t("app") + " – " + t("t_" + view));
        renderNav(view);

        header.removeAll();
        JLabel title = new JLabel(t("t_" + view));
        title.setFont(font(27, Font.BOLD));
        title.setForeground(INK);
        JPanel langs = flow(FlowLayout.RIGHT);
        for (String l : LANGS) {
            langs.add(btn("uk".equals(l) ? "UA" : l.toUpperCase(Locale.ROOT), l.equals(s(S, "lang")) ? "pri" : "", () -> {
                S.put("lang", l);
                saveSoon();
                render();
            }));
        }
        header.add(title, BorderLayout.CENTER);
        header.add(langs, BorderLayout.EAST);

        footer.removeAll();
        footer.add(muted("© " + LocalDate.now().getYear() + " · " + t("author") + ": " + AUTHOR), BorderLayout.WEST);
        footer.add(muted(t("credit_txt")), BorderLayout.EAST);

        int pos = scroll.getVerticalScrollBar().getValue();
        scroll.setViewportView(switch (view) {
            case "new" -> viewNew();
            case "docs" -> viewDocs();
            case "inbox" -> viewInbox();
            case "settings" -> viewSettings();
            default -> viewDash();
        });
        frame.revalidate();
        frame.repaint();
        SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(pos));
    }

    static void renderNav(String view) {
        nav.removeAll();
        JPanel top = box(vbox(5));
        JLabel brand = new JLabel(t("app"), icon("logo", 34, ACCENT), SwingConstants.LEFT);
        brand.setFont(font(18, Font.BOLD));
        brand.setForeground(Color.WHITE);
        brand.setIconTextGap(10);
        top.add(brand);
        Wrap tag = text(t("tagline"), 11, Font.PLAIN, new Color(0xcfe6e2));
        tag.setBorder(new EmptyBorder(0, 4, 14, 0));
        top.add(tag);
        for (String v : VIEWS) {
            boolean on = v.equals(view);
            Color fg = on ? Color.WHITE : new Color(0xcfe6e2);
            RButton b = new RButton(t("nav_" + v), icon(v, 20, fg), fg, on ? new Color(255, 255, 255, 45) : null, null, () -> go(v));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            top.add(b);
        }
        nav.add(top, BorderLayout.NORTH);
        nav.add(text("XRechnung 3.0 · EN 16931\n" + t("autosave") + "\n\n" + t("author") + ": " + AUTHOR,
            11, Font.PLAIN, new Color(0xa9c9c4)), BorderLayout.SOUTH);
    }

    /* ---------- Dashboard ---------- */
    record Deadline(LocalDateTime target, LocalDateTime from, String key) { }

    static Deadline deadline() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime d26 = LocalDate.of(2026, 1, 1).atStartOfDay();
        LocalDateTime d27 = d26.plusYears(1);
        LocalDateTime d28 = d26.plusYears(2);
        return now.isBefore(d27) ? new Deadline(d27, d26, "cd_27") : now.isBefore(d28) ? new Deadline(d28, d27, "cd_28") : null;
    }

    static class Ring extends JComponent {
        double progress;
        String number = "–";

        Ring() {
            setPreferredSize(new Dimension(150, 150));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D q = g2(g);
            int d = Math.min(getWidth(), getHeight()) - 16;
            int x = (getWidth() - d) / 2;
            int y = (getHeight() - d) / 2;
            q.setStroke(new BasicStroke(12, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            q.setColor(new Color(255, 255, 255, 40));
            q.drawOval(x, y, d, d);
            q.setColor(ACCENT);
            q.draw(new Arc2D.Double(x, y, d, d, 90, -360 * progress, Arc2D.OPEN));
            q.setColor(Color.WHITE);
            q.setFont(font(38, Font.BOLD));
            q.drawString(number, (getWidth() - q.getFontMetrics().stringWidth(number)) / 2, getHeight() / 2 + 10);
            q.setFont(font(12, Font.PLAIN));
            q.drawString(t("days"), (getWidth() - q.getFontMetrics().stringWidth(t("days"))) / 2, getHeight() / 2 + 28);
            q.dispose();
        }
    }

    static Ring ring;
    static JLabel[] clock;

    static void tick() {
        Deadline dl = deadline();
        if (dl == null || ring == null || !"dash".equals(s(S, "view"))) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Duration d = Duration.between(now, dl.target());
        long[] v = {d.toDays(), d.toHoursPart(), d.toMinutesPart(), d.toSecondsPart()};
        for (int i = 0; i < 4; i++) {
            clock[i].setText(String.format("%02d", v[i]));
        }
        ring.number = String.valueOf(v[0]);
        double total = Duration.between(dl.from(), dl.target()).toSeconds();
        ring.progress = Math.max(0, Math.min(1, Duration.between(dl.from(), now).toSeconds() / total));
        ring.repaint();
    }

    static Component viewDash() {
        Deadline dl = deadline();
        Map<String, Object> company = obj(S, "company");
        String duty = s(company, "turnover").isBlank() ? "duty_unknown"
            : num(company.get("turnover")).compareTo(new BigDecimal("800000")) > 0 ? "duty_over" : "duty_under";
        JPanel info = box(vbox(12), text(dl == null ? t("cd_live") : t(dl.key()), 20, Font.BOLD, Color.WHITE));
        Color glass = new Color(255, 255, 255, 30);
        Card hero = new Card(dl == null ? vbox(0) : new Grid(24, 0, -150, 1), BRAND2, null, 22);
        ring = null;
        if (dl != null) {
            ring = new Ring();
            clock = new JLabel[4];
            String[] keys = {"days", "hours", "minutes", "seconds"};
            JPanel cl = box(new Grid(10, 0, -78, -78, -78, -78, 1));
            for (int i = 0; i < 4; i++) {
                clock[i] = new JLabel("00", SwingConstants.CENTER);
                clock[i].setFont(font(22, Font.BOLD));
                clock[i].setForeground(Color.WHITE);
                cl.add(new Card(vbox(0), glass, null, 8, clock[i],
                    new Wrap(t(keys[i]), font(11, Font.PLAIN), Color.WHITE, SwingConstants.CENTER)));
            }
            info.add(cl);
            hero.add(ring);
        }
        info.add(new Card(vbox(0), glass, null, 10, text(t(duty), 14, Font.PLAIN, Color.WHITE)));
        hero.add(info);

        List<Map<String, Object>> docs = list(S, "docs");
        long outs = docs.stream().filter(d -> "out".equals(s(d, "dir"))).count();
        BigDecimal vol = docs.stream().map(d -> num(d.get("gross"))).reduce(BigDecimal.ZERO, BigDecimal::add);
        String until = docs.stream().map(d -> s(d, "retainUntil")).max(Comparator.naturalOrder()).orElse("");
        JPanel stats = box(new Grid(16, 200, 1, 1, 1, 1),
            stat("send", String.valueOf(outs), "st_out"), stat("inbox", String.valueOf(docs.size() - outs), "st_in"),
            stat("euro", money(vol, "EUR"), "st_vol"), stat("lock", fmtDate(until), "st_arch"));
        JPanel infos = box(new Grid(16, 200, 1, 1, 1, 1));
        String[] tags = {"XML > PDF", "SHA-256 · 8", "TypeCode 389", "OCR → XML"};
        for (int i = 1; i <= 4; i++) {
            infos.add(card(text(tags[i - 1], 12, Font.BOLD, new Color(0x7a5600)),
                text(t("i" + i + "_t"), 15, Font.BOLD, INK), muted(t("i" + i + "_b"))));
        }
        Card recent = card(heading(t("recent")));
        sorted(docs).stream().limit(5).forEach(d -> recent.add(docItem(d)));
        if (docs.isEmpty()) {
            recent.add(muted(t("none")));
            recent.add(flow(FlowLayout.LEFT, btn(t("nav_new"), "pri", () -> go("new")), btn(t("nav_inbox"), "", () -> go("inbox"))));
        } else {
            recent.add(flow(FlowLayout.RIGHT, btn(t("all"), "", () -> go("docs"))));
        }
        Page p = new Page(hero, stats, infos, recent);
        tick();
        return p;
    }

    static Card stat(String ic, String value, String key) {
        Card c = card(box(new Grid(12, 0, -46, 1), new Tile("", icon(ic, 24, BRAND), BRAND, BRAND_SOFT, 14),
            box(vbox(2), text(value, 19, Font.BOLD, INK), muted(t(key)))));
        return c;
    }

    static List<Map<String, Object>> sorted(List<Map<String, Object>> docs) {
        List<Map<String, Object>> r = new ArrayList<>(docs);
        r.sort(Comparator.comparing((Map<String, Object> d) -> s(d, "storedAt")).reversed());
        return r;
    }

    static Component docItem(Map<String, Object> d) {
        boolean out = "out".equals(s(d, "dir"));
        boolean gold = "389".equals(s(d, "type"));
        JLabel no = new JLabel(s(d, "number"));
        no.setFont(font(14, Font.BOLD));
        no.setForeground(INK);
        JPanel t1 = flow(FlowLayout.LEFT, no,
            new Tile(s(d, "type"), null, gold ? new Color(0x7a5600) : MUTED, gold ? ACCENT_SOFT : BG, 11),
            new Tile(t(out ? "st_sent" : "st_received"), null, OK, OK_SOFT, 11));
        JLabel t2 = new JLabel("  " + s(d, "partner") + " · " + fmtDate(s(d, "issueDate")));
        t2.setFont(font(12, Font.PLAIN));
        t2.setForeground(MUTED);
        Card c = new Card(new Grid(12, 0, -42, 1, -190), Color.WHITE, LINE, 12,
            new Tile(out ? "↑" : "↓", null, out ? BRAND : new Color(0x8a6100), out ? BRAND_SOFT : ACCENT_SOFT, 17),
            box(vbox(4), t1, t2),
            box(vbox(4), right(money(num(d.get("gross")), s(d, "currency")), Font.BOLD, INK),
                right(t("retain") + " " + fmtDate(s(d, "retainUntil")), Font.PLAIN, MUTED)));
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                openDoc(d);
            }
        });
        return c;
    }

    /* ---------- Create ---------- */
    static JPanel totalsBox;
    static JPanel checksBox;
    static List<JLabel> netLabels = new ArrayList<>();

    static String nextNumber(String type) {
        String p = "389".equals(type) ? "GS" : "381".equals(type) ? "KR" : "RE";
        return p + "-" + LocalDate.now().getYear() + "-" + String.format("%04d", num(S.get("seq")).intValue());
    }

    static Map<String, Object> newLine(String vat) {
        return map("name", "", "qty", "1", "unit", "C62", "price", "", "vat", vat);
    }

    static Map<String, Object> draft() {
        Map<String, Object> d = obj(S, "draft");
        if (d == null) {
            List<Map<String, Object>> cs = list(S, "contacts");
            Map<String, Object> p = cs.isEmpty() ? null : cs.get(0);
            LocalDate n = LocalDate.now();
            List<Map<String, Object>> lines = new ArrayList<>();
            lines.add(newLine("19"));
            d = map("type", "380", "partnerId", s(p, "id"), "number", nextNumber("380"), "issueDate", n.toString(),
                "deliveryDate", n.toString(), "dueDate", n.plusDays(14).toString(), "buyerRef", s(p, "buyerRef"),
                "note", "", "lines", lines);
            S.put("draft", d);
            saveSoon();
        }
        return d;
    }

    static Map<String, Object> contact(String id) {
        return list(S, "contacts").stream().filter(c -> s(c, "id").equals(id)).findFirst().orElse(null);
    }

    static Map<String, Object> seller(Map<String, Object> d) {
        return "389".equals(s(d, "type")) ? contact(s(d, "partnerId")) : obj(S, "company");
    }

    static Map<String, Object> buyer(Map<String, Object> d) {
        return "389".equals(s(d, "type")) ? obj(S, "company") : contact(s(d, "partnerId"));
    }

    static List<String> validate(Map<String, Object> d) {
        List<String> e = new ArrayList<>();
        Map<String, Object> sel = seller(d);
        Map<String, Object> buy = buyer(d);
        if (s(obj(S, "company"), "name").isBlank()) {
            e.add(t("v_company"));
        }
        if (contact(s(d, "partnerId")) == null) {
            e.add(t("v_partner"));
        }
        if (sel != null) {
            String n = or(s(sel, "name"), "?");
            if (!vatOk(s(sel, "vatId"))) {
                e.add(t("v_vat", "n", n));
            }
            if (!ibanOk(s(sel, "iban"))) {
                e.add(t("v_iban", "n", n));
            }
            if (s(sel, "email").isBlank()) {
                e.add(t("v_email", "n", n));
            }
            if (s(sel, "phone").isBlank()) {
                e.add(t("v_phone", "n", n));
            }
            if (s(sel, "street").isBlank() || s(sel, "zip").isBlank() || s(sel, "city").isBlank()) {
                e.add(t("v_addr", "n", n));
            }
        }
        if (buy != null) {
            String n = or(s(buy, "name"), "?");
            if (s(buy, "email").isBlank()) {
                e.add(t("v_email", "n", n));
            }
            if (s(buy, "zip").isBlank() || s(buy, "city").isBlank()) {
                e.add(t("v_addr", "n", n));
            }
        }
        if (s(d, "number").isBlank()) {
            e.add(t("v_number"));
        } else if (list(S, "docs").stream().anyMatch(x -> "out".equals(s(x, "dir")) && s(x, "number").equals(s(d, "number")))) {
            e.add(t("v_dup"));
        }
        if (isoDate(s(d, "issueDate")) == null || isoDate(s(d, "deliveryDate")) == null) {
            e.add(t("v_dates"));
        }
        int i = 0;
        for (Map<String, Object> l : list(d, "lines")) {
            i++;
            if ((!s(l, "name").isBlank() || !s(l, "price").isBlank()) && !lineOk(l)) {
                e.add(t("v_line_inc", "i", String.valueOf(i)));
            }
        }
        if (validLines(d).isEmpty()) {
            e.add(t("v_lines"));
        }
        return e;
    }

    static JTextField draftInput(Map<String, Object> d, String key) {
        return input(s(d, key), v -> {
            d.put(key, v.trim());
            saveSoon();
            refreshTotals();
        });
    }

    static JTextField dateInput(Map<String, Object> d, String key) {
        String shown = s(d, key).isEmpty() ? "" : fmtDate(s(d, key));
        JTextField[] ref = new JTextField[1];
        ref[0] = input(shown, v -> {
            String date = parseDate(v);
            d.put(key, date);
            ref[0].setForeground(date.isEmpty() ? ERR : INK);
            saveSoon();
            refreshTotals();
        });
        return ref[0];
    }

    static Component viewNew() {
        Map<String, Object> d = draft();
        List<Choice> types = List.of(new Choice("380", t("type_380")), new Choice("389", t("type_389")), new Choice("381", t("type_381")));
        List<Choice> partners = new ArrayList<>();
        if (contact(s(d, "partnerId")) == null) {
            partners.add(new Choice("", "–"));
        }
        list(S, "contacts").forEach(c -> partners.add(new Choice(s(c, "id"), s(c, "name"))));
        JComboBox<Choice> type = combo(types, s(d, "type"), v -> {
            if (!v.equals(s(d, "type"))) {
                d.put("type", v);
                d.put("number", nextNumber(v));
                saveSoon();
                SwingUtilities.invokeLater(EInvoiceApp::render);
            }
        });
        JComboBox<Choice> partner = combo(partners, s(d, "partnerId"), v -> {
            if (!v.equals(s(d, "partnerId"))) {
                d.put("partnerId", v);
                if (!s(contact(v), "buyerRef").isBlank()) {
                    d.put("buyerRef", s(contact(v), "buyerRef"));
                }
                saveSoon();
                SwingUtilities.invokeLater(EInvoiceApp::render);
            }
        });
        JPanel partnerRow = box(new Grid(8, 0, 1, -110), partner, btn(t("f_addp"), "", () -> {
            startEdit("new");
            go("settings");
        }));
        JPanel form = box(new Grid(16, 240, 1, 1, 1),
            field(t("f_type"), type), field(t("f_partner"), partnerRow), field(t("f_number"), draftInput(d, "number")),
            field(t("f_issue"), dateInput(d, "issueDate")), field(t("f_delivery"), dateInput(d, "deliveryDate")),
            field(t("f_due"), dateInput(d, "dueDate")), field(t("f_buyerref"), draftInput(d, "buyerRef")),
            field(t("f_note"), draftInput(d, "note")));

        double[] cols = {2.6, .9, 1, 1, .8, 1.1, -44};
        Card lines = card(heading(t("lines")));
        JPanel head = box(new Grid(8, 0, cols));
        for (String k : new String[] {"l_desc", "l_qty", "l_unit", "l_price", "l_vat"}) {
            head.add(text(t(k), 12, Font.BOLD, MUTED));
        }
        head.add(right(t("l_net"), Font.BOLD, MUTED));
        head.add(new JLabel());
        lines.add(head);
        netLabels = new ArrayList<>();
        List<Choice> units = UNITS.stream().map(u -> new Choice(u, t("u_" + u))).toList();
        List<Choice> vats = List.of(new Choice("19", "19 %"), new Choice("7", "7 %"), new Choice("0", "0 %"));
        for (Map<String, Object> l : list(d, "lines")) {
            JLabel net = new JLabel("–", SwingConstants.RIGHT);
            net.setFont(font(13, Font.BOLD));
            net.setForeground(INK);
            netLabels.add(net);
            lines.add(box(new Grid(8, 0, cols), draftInput(l, "name"), draftInput(l, "qty"),
                combo(units, s(l, "unit"), v -> {
                    l.put("unit", v);
                    saveSoon();
                }), draftInput(l, "price"),
                combo(vats, s(l, "vat"), v -> {
                    l.put("vat", v);
                    saveSoon();
                    refreshTotals();
                }), net, btn("×", "danger", () -> {
                    List<Map<String, Object>> all = list(d, "lines");
                    all.removeIf(x -> x == l);
                    if (all.isEmpty()) {
                        all.add(newLine("19"));
                    }
                    saveSoon();
                    render();
                })));
        }
        lines.add(flow(FlowLayout.LEFT, btn(t("add_line"), "", () -> {
            List<Map<String, Object>> all = list(d, "lines");
            all.add(newLine(s(all.get(all.size() - 1), "vat")));
            saveSoon();
            render();
        })));
        totalsBox = box(vbox(6));
        lines.add(box(new Grid(0, 0, 1, -380), new JLabel(), totalsBox));
        checksBox = box(vbox(6));
        JPanel actions = flow(FlowLayout.RIGHT, btn(t("discard"), "danger", () -> {
            S.put("draft", null);
            saveSoon();
            render();
        }), btn(t("preview_xml"), "", () -> showXml("XRechnung 3.0 · CII", genCII(d, seller(d), buyer(d), notes(d)))),
            btn(t("send"), "pri", EInvoiceApp::send));
        Page p = new Page(card(form, hint(t("389".equals(s(d, "type")) ? "role_389" : "role_380"))), lines,
            card(heading(t("checks")), checksBox), actions);
        refreshTotals();
        return p;
    }

    static JPanel sumRow(String label, String value, int size, int style, Color c) {
        return box(new Grid(8, 0, 1.6, 1), text(label, size, style, c),
            new Wrap(value, font(size, style), c, SwingConstants.RIGHT));
    }

    static JPanel checkRow(boolean ok, String msg) {
        return box(new Grid(8, 0, -20, 1), text(ok ? "✓" : "✕", 14, Font.BOLD, ok ? OK : ERR), text(msg));
    }

    static void refreshTotals() {
        Map<String, Object> d = obj(S, "draft");
        if (d == null || totalsBox == null) {
            return;
        }
        List<Map<String, Object>> lines = list(d, "lines");
        for (int i = 0; i < lines.size() && i < netLabels.size(); i++) {
            netLabels.get(i).setText(parseNum(lines.get(i).get("price")) == null ? "–" : money(lineNet(lines.get(i)), "EUR"));
        }
        Totals tot = calc(d);
        totalsBox.removeAll();
        totalsBox.add(sumRow(t("net"), money(tot.net(), "EUR"), 14, Font.PLAIN, INK));
        for (Tax g : tot.groups()) {
            totalsBox.add(sumRow(t("vat") + " " + nfmt(g.rate(), 0) + " % " + t("on") + " " + money(g.base(), "EUR"),
                money(g.amount(), "EUR"), 13, Font.PLAIN, MUTED));
        }
        totalsBox.add(sumRow(t("gross"), money(tot.gross(), "EUR"), 18, Font.BOLD, INK));
        checksBox.removeAll();
        List<String> errors = validate(d);
        errors.forEach(x -> checksBox.add(checkRow(false, x)));
        if (errors.isEmpty()) {
            checksBox.add(checkRow(true, t("ready")));
        }
        totalsBox.revalidate();
        checksBox.revalidate();
        frame.repaint();
    }

    static List<String> notes(Map<String, Object> d) {
        List<String> n = new ArrayList<>();
        if ("389".equals(s(d, "type"))) {
            n.add("Gutschrift");
        }
        if (!s(d, "note").isBlank()) {
            n.add(s(d, "note"));
        }
        return n;
    }

    static void send() {
        Map<String, Object> d = draft();
        List<String> errors = validate(d);
        if (!errors.isEmpty()) {
            toast(errors.get(0), "err");
            return;
        }
        String xml = genCII(d, seller(d), buyer(d), notes(d));
        byte[] bytes = xml.getBytes(StandardCharsets.UTF_8);
        String number = s(d, "number");
        String file = number.replaceAll("[\\\\/:*?\"<>|]", "_") + ".xml";
        Map<String, Object> partner = contact(s(d, "partnerId"));
        Map<String, Object> doc = map("id", uid(), "dir", "out", "type", s(d, "type"), "number", number,
            "issueDate", s(d, "issueDate"), "partner", s(partner, "name"), "gross", calc(d).gross(), "currency", "EUR",
            "xml", xml, "orig", Base64.getEncoder().encodeToString(bytes), "fileName", file, "hash", sha256(bytes),
            "source", "XRechnung CII", "storedAt", Instant.now().toString(), "retainUntil", retainUntil(s(d, "issueDate")));
        int seq = num(S.get("seq")).intValue();
        list(S, "docs").add(doc);
        S.put("seq", seq + 1);
        S.put("draft", null);
        if (!save()) {
            list(S, "docs").remove(doc);
            S.put("seq", seq);
            S.put("draft", d);
            return;
        }
        saveFile(file, bytes);
        mail(s(partner, "email"), "E-Rechnung " + number, t("mail_body", "n", number));
        S.put("docTab", "out");
        go("docs");
        toast(t("sent_toast"), "ok");
    }

    static String enc(String x) {
        return URLEncoder.encode(x, StandardCharsets.UTF_8).replace("+", "%20");
    }

    static void mail(String to, String subject, String body) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MAIL)) {
                Desktop.getDesktop().mail(URI.create("mailto:" + enc(to).replace("%40", "@") + "?subject=" + enc(subject)
                    + "&body=" + enc(body.replace("\n", "\r\n"))));
            }
        } catch (Exception e) {
            e.printStackTrace(); // No mail client configured; the invoice is archived anyway.
        }
    }

    static boolean saveFile(String name, byte[] data) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(fc.getCurrentDirectory(), name));
        if (fc.showSaveDialog(dialog != null && dialog.isShowing() ? dialog : frame) != JFileChooser.APPROVE_OPTION) {
            return false;
        }
        File f = fc.getSelectedFile();
        if (f.exists() && !confirm(t("overwrite_q"))) {
            return false;
        }
        try {
            Files.write(f.toPath(), data);
            return true;
        } catch (IOException e) {
            toast(t("err_file"), "err");
            return false;
        }
    }

    /* ---------- Documents ---------- */
    static Component viewDocs() {
        String tab = s(S, "docTab");
        JPanel tabs = flow(FlowLayout.LEFT);
        for (String k : new String[] {"out", "in"}) {
            long n = list(S, "docs").stream().filter(d -> k.equals(s(d, "dir"))).count();
            tabs.add(btn(t("tab_" + k) + " (" + n + ")", k.equals(tab) ? "pri" : "", () -> {
                S.put("docTab", k);
                go("docs");
            }));
        }
        JPanel items = box(vbox(10));
        sorted(list(S, "docs")).stream().filter(d -> tab.equals(s(d, "dir"))).forEach(d -> items.add(docItem(d)));
        if (items.getComponentCount() == 0) {
            items.add(card(muted(t("none"))));
        }
        return new Page(tabs, items, muted(t("storage_note")));
    }

    /* ---------- Inbox ---------- */
    record Pending(Inv parsed, String xml, byte[] orig, String fileName, String hash, boolean fromPdf) { }

    static Pending pending;

    static Component viewInbox() {
        Card drop = new Card(vbox(8), new Color(0xfaf8f2), new Color(0xc7c1ae), 34,
            new JLabel(icon("inbox", 44, BRAND)),
            new Wrap(t("drop"), font(16, Font.BOLD), INK, SwingConstants.CENTER),
            new Wrap(t("drop2") + " · .xml · .pdf (ZUGFeRD / Factur-X)", font(13, Font.PLAIN), MUTED, SwingConstants.CENTER));
        drop.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        drop.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                JFileChooser fc = new JFileChooser();
                fc.setFileFilter(new FileNameExtensionFilter("XML / PDF", "xml", "pdf"));
                if (fc.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
                    handleFile(fc.getSelectedFile());
                }
            }
        });
        drop.setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport x) {
                return x.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override public boolean importData(TransferSupport x) {
                try {
                    List<?> files = (List<?>) x.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    if (files.isEmpty()) {
                        return false;
                    }
                    handleFile((File) files.get(0));
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }
        });
        Page page = new Page(drop, flow(FlowLayout.LEFT, btn(t("sample"), "gold", EInvoiceApp::loadSample)));
        if (pending != null) {
            Pending p = pending;
            Card res = card(heading(t("res") + " · " + p.parsed().format));
            if (p.fromPdf()) {
                res.add(hint(t("c_pdf")));
            }
            checkParsed(p.parsed()).forEach(c -> res.add(checkRow(c.ok(), c.msg())));
            res.add(new Card(vbox(0), PALE, null, 9, muted(t("a_hash") + ": " + p.hash())));
            res.add(flow(FlowLayout.RIGHT, btn("XML", "", () -> showXml(p.fileName(), p.xml())),
                btn(t("arch_btn"), "pri", EInvoiceApp::archivePending)));
            res.add(preview(p.parsed()));
            page.add(res);
        }
        return page;
    }

    static Pending readInvoice(String name, byte[] b) {
        boolean pdf = name.toLowerCase(Locale.ROOT).endsWith(".pdf") || (b.length > 1 && b[0] == '%' && b[1] == 'P');
        String xml = pdf ? xmlFromPdf(b) : decodeXml(b);
        if (xml == null) {
            throw new IllegalArgumentException("err_noxml");
        }
        return new Pending(parseXml(xml), xml, b, name, sha256(b), pdf);
    }

    static void handleFile(File f) {
        frame.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Pending, Void>() {
            @Override protected Pending doInBackground() throws Exception {
                return readInvoice(f.getName(), Files.readAllBytes(f.toPath()));
            }

            @Override protected void done() {
                frame.setCursor(Cursor.getDefaultCursor());
                try {
                    pending = get();
                    go("inbox");
                } catch (Exception e) {
                    Throwable c = e.getCause();
                    toast(t(c instanceof IllegalArgumentException && I18N.containsKey(String.valueOf(c.getMessage()))
                        ? c.getMessage() : c instanceof IOException ? "err_file" : "err_xml"), "err");
                }
            }
        }.execute();
    }

    static void loadSample() {
        Map<String, Object> def = defaults();
        Map<String, Object> me = new LinkedHashMap<>(obj(s(obj(S, "company"), "name").isBlank() ? def : S, "company"));
        if (s(me, "phone").isBlank()) {
            me.put("phone", "+49 34202 1234");
        }
        LocalDate n = LocalDate.now();
        LocalDate pm = n.withDayOfMonth(1).minusDays(1);
        String month = pm.toString().substring(0, 7);
        List<Map<String, Object>> lines = new ArrayList<>();
        lines.add(map("name", "Rohmilch (4,0 % Fett / 3,4 % Eiweiß)", "qty", "38450", "unit", "KGM", "price", "0.472", "vat", "7"));
        lines.add(map("name", "Qualitätszuschlag S-Klasse", "qty", "38450", "unit", "KGM", "price", "0.01", "vat", "7"));
        lines.add(map("name", "Fettkorrektur +0,18 %", "qty", "1", "unit", "LS", "price", "125.3", "vat", "7"));
        Map<String, Object> d = map("type", "389", "number", "GS-ME-" + month + "-0815", "issueDate", n.toString(),
            "deliveryDate", pm.toString(), "dueDate", n.plusDays(10).toString(), "buyerRef", "MILCH-" + n.getYear(), "lines", lines);
        String xml = genCII(d, me, list(def, "contacts").get(0), List.of("Gutschrift", "Milchgeldabrechnung " + month));
        pending = readInvoice("Gutschrift_Molkerei_" + month + ".xml", xml.getBytes(StandardCharsets.UTF_8));
        go("inbox");
    }

    static void archivePending() {
        Pending x = pending;
        Inv p = x.parsed();
        if (list(S, "docs").stream().anyMatch(d -> s(d, "hash").equals(x.hash()))) {
            toast(t("dup"), "err");
            return;
        }
        Map<String, Object> doc = map("id", uid(), "dir", "in", "type", p.type, "number", p.number, "issueDate", p.issueDate,
            "partner", s("389".equals(p.type) ? p.buyer : p.seller, "name"), "gross", p.grand, "currency", p.currency,
            "xml", x.xml(), "orig", Base64.getEncoder().encodeToString(x.orig()), "fileName", x.fileName(), "hash", x.hash(),
            "source", p.format + (x.fromPdf() ? " (PDF/A-3)" : ""), "storedAt", Instant.now().toString(),
            "retainUntil", retainUntil(p.issueDate));
        list(S, "docs").add(doc);
        if (!save()) {
            list(S, "docs").remove(doc);
            return;
        }
        pending = null;
        S.put("docTab", "in");
        go("docs");
        toast(t("archived"), "ok");
    }

    /* ---------- Invoice preview & printing ---------- */
    static JPanel partyBox(String label, Map<String, Object> p) {
        String x = s(p, "street") + "\n" + (s(p, "zip") + " " + s(p, "city") + " " + s(p, "country")).trim()
            + (s(p, "vatId").isEmpty() ? "" : "\n" + t("p_vatid") + ": " + s(p, "vatId"))
            + (s(p, "email").isEmpty() ? "" : "\n" + s(p, "email"));
        return box(vbox(3), text(label.toUpperCase(loc()), 11, Font.BOLD, MUTED), text(s(p, "name"), 14, Font.BOLD, INK),
            text(x, 13, Font.PLAIN, INK));
    }

    static JPanel preview(Inv p) {
        String type = I18N.containsKey("type_" + p.type) ? t("type_" + p.type) : p.type;
        String dates = t("p_date") + ": " + fmtDate(p.issueDate) + "\n" + t("p_delivery") + ": " + fmtDate(p.deliveryDate)
            + (p.dueDate.isEmpty() ? "" : "\n" + t("p_due") + ": " + fmtDate(p.dueDate));
        JPanel head = box(new Grid(16, 0, 2, 1), box(vbox(3), text(type.toUpperCase(loc()), 12, Font.BOLD, BRAND),
            text(p.number, 21, Font.BOLD, INK)), right(dates, Font.PLAIN, INK));
        head.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 3, 0, BRAND), new EmptyBorder(0, 0, 12, 0)));
        Card c = new Card(vbox(14), Color.WHITE, LINE, 20, head,
            box(new Grid(16, 0, 1, 1), partyBox(t("p_seller"), p.seller), partyBox(t("p_buyer"), p.buyer)));
        JPanel table = box(vbox(0));
        double[] cols = {-32, 3, 1.3, 1.1, .8, 1.3};
        table.add(tableRow(cols, Font.BOLD, MUTED, t("p_pos"), t("l_desc"), t("l_qty"), t("l_price"), t("l_vat"), t("l_net")));
        int i = 0;
        for (InvLine l : p.lines) {
            String unit = I18N.containsKey("u_" + l.unit()) ? t("u_" + l.unit()) : l.unit();
            table.add(tableRow(cols, Font.PLAIN, INK, String.valueOf(++i), l.name(), nfmt(l.qty(), 0) + " " + unit,
                nfmt(l.price(), 2), nfmt(l.vat(), 0) + " %", money(l.net(), p.currency)));
        }
        c.add(table);
        JPanel sums = box(vbox(6), sumRow(t("net"), money(p.taxBasis.signum() == 0 ? p.lineTotal : p.taxBasis, p.currency), 14, Font.PLAIN, INK));
        for (Tax x : p.taxes) {
            sums.add(sumRow(t("vat") + " " + nfmt(x.rate(), 0) + " % (" + money(x.base(), p.currency) + ")",
                money(x.amount(), p.currency), 13, Font.PLAIN, MUTED));
        }
        sums.add(sumRow(t("gross"), money(p.grand, p.currency), 18, Font.BOLD, INK));
        if (p.payable.subtract(p.grand).abs().compareTo(new BigDecimal("0.005")) > 0) {
            sums.add(sumRow(t("payable"), money(p.payable, p.currency), 14, Font.BOLD, INK));
        }
        c.add(box(new Grid(0, 0, 1, -360), new JLabel(), sums));
        if (!p.iban.isEmpty()) {
            c.add(new Card(vbox(0), PALE, null, 10, text("IBAN " + p.iban.replaceAll("(.{4})", "$1 ").trim()
                + (p.dueDate.isEmpty() ? "" : " · " + t("p_due") + " " + fmtDate(p.dueDate)), 13, Font.BOLD, INK)));
        }
        if (!p.notes.isEmpty()) {
            c.add(new Card(vbox(0), PALE, null, 10, text(String.join("\n", p.notes), 13, Font.PLAIN, INK)));
        }
        c.add(text(p.format + " · " + p.profile, 11, Font.PLAIN, MUTED));
        return c;
    }

    static JPanel tableRow(double[] cols, int style, Color c, String... cells) {
        JPanel r = box(new Grid(8, 0, cols));
        r.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, LINE), new EmptyBorder(7, 0, 7, 0)));
        for (int i = 0; i < cells.length; i++) {
            r.add(i < 2 ? text(cells[i], 13, style, c) : right(cells[i], style, c));
        }
        return r;
    }

    static void layoutTree(Container c) {
        c.doLayout();
        for (Component x : c.getComponents()) {
            if (x instanceof Container k) {
                layoutTree(k);
            }
        }
    }

    /** Collects vertical extents of all text blocks so that page breaks do not cut through them. */
    static void collect(Container c, int y, List<int[]> out) {
        for (Component x : c.getComponents()) {
            int top = y + x.getY();
            if (x instanceof Wrap) {
                out.add(new int[] {top, top + x.getHeight()});
            } else if (x instanceof Container k) {
                collect(k, top, out);
            }
        }
    }

    static void printInvoice(Inv inv) {
        JPanel p = preview(inv);
        int w = 720;
        int h = hfw(p, w);
        p.setSize(w, h);
        layoutTree(p);
        List<int[]> blocks = new ArrayList<>();
        collect(p, 0, blocks);
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(inv.number);
        job.setPrintable((g, pf, page) -> {
            double scale = pf.getImageableWidth() / w;
            int ph = (int) (pf.getImageableHeight() / scale);
            int from = 0;
            int to = 0;
            for (int i = 0; i <= page; i++) {
                from = to;
                if (from >= h) {
                    return Printable.NO_SUCH_PAGE;
                }
                to = Math.min(h, from + ph);
                boolean moved = to < h;
                while (moved) {
                    moved = false;
                    for (int[] b : blocks) {
                        if (b[0] < to && b[1] > to && b[0] > from) {
                            to = b[0];
                            moved = true;
                        }
                    }
                }
            }
            Graphics2D q = (Graphics2D) g.create();
            q.translate(pf.getImageableX(), pf.getImageableY());
            q.scale(scale, scale);
            q.clipRect(0, 0, w, to - from);
            q.translate(0, -from);
            p.print(q);
            q.dispose();
            return Printable.PAGE_EXISTS;
        });
        if (job.printDialog()) {
            try {
                job.print();
            } catch (Exception e) {
                toast(String.valueOf(e.getMessage()), "err");
            }
        }
    }

    /* ---------- Dialogs ---------- */
    static JScrollPane xmlPane(String xml) {
        JTextPane tp = new JTextPane();
        tp.setText(xml);
        tp.setEditable(false);
        tp.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        tp.setBackground(new Color(0x0e1b1f));
        tp.setForeground(new Color(0xcfe3df));
        if (xml.length() < 300_000) {
            try {
                StyledDocument doc = tp.getStyledDocument();
                String x = doc.getText(0, doc.getLength());
                paint(doc, x, "</?([\\w:.-]+)", 1, new Color(0x7fd1c7));
                paint(doc, x, "([\\w:-]+)=\"[^\"]*\"", 1, ACCENT);
                paint(doc, x, "=(\"[^\"]*\")", 1, new Color(0xf2d394));
            } catch (javax.swing.text.BadLocationException e) {
                throw new IllegalStateException(e);
            }
        }
        tp.setCaretPosition(0);
        JPanel noWrap = new JPanel(new BorderLayout());
        noWrap.add(tp);
        JScrollPane sp = new JScrollPane(noWrap);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.setBorder(null);
        return sp;
    }

    static void paint(StyledDocument doc, String x, String regex, int group, Color c) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        Matcher m = Pattern.compile(regex).matcher(x);
        while (m.find()) {
            doc.setCharacterAttributes(m.start(group), m.end(group) - m.start(group), a, false);
        }
    }

    static void showDialog(String title, JComponent body, JComponent buttons) {
        hideToast();
        JDialog dlg = new JDialog(frame, title, true);
        dialog = dlg;
        dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dlg.getRootPane().registerKeyboardAction(e -> dlg.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
        buttons.setBorder(new EmptyBorder(10, 10, 10, 10));
        dlg.add(body, BorderLayout.CENTER);
        dlg.add(buttons, BorderLayout.SOUTH);
        dlg.setSize(900, Math.min(720, Math.max(420, frame.getHeight() - 40)));
        dlg.setLocationRelativeTo(frame);
        dlg.setVisible(true); // blocks until closed
        dialog = null;
    }

    static void showXml(String title, String xml) {
        showDialog(title, xmlPane(xml), flow(FlowLayout.RIGHT, btn(t("m_close"), "", () -> dialog.dispose())));
    }

    static void openDoc(Map<String, Object> d) {
        Inv inv = null;
        try {
            inv = parseXml(s(d, "xml"));
        } catch (IllegalArgumentException e) {
            // Shown as an error in the readable view.
        }
        Inv parsed = inv;
        String stored = s(d, "storedAt");
        try {
            stored = Instant.parse(stored).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(loc()));
        } catch (Exception e) {
            // Keep the raw value.
        }
        Page info = new Page(field(t("a_file"), text(s(d, "fileName"))), field(t("a_src"), text(s(d, "source"))),
            field(t("a_stored"), text(stored)), field(t("retain"), text(fmtDate(s(d, "retainUntil")))),
            field(t("a_hash"), text(s(d, "hash"))), muted(t("locked", "d", fmtDate(s(d, "retainUntil")))));
        info.setBorder(new EmptyBorder(18, 18, 18, 18));
        Page view = new Page(parsed == null ? muted(t("err_xml")) : preview(parsed));
        view.setBorder(new EmptyBorder(14, 14, 14, 14));
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab(t("m_view"), scroller(view));
        tabs.addTab(t("m_xml"), xmlPane(s(d, "xml")));
        tabs.addTab(t("m_info"), scroller(info));
        JPanel buttons = flow(FlowLayout.RIGHT);
        buttons.add(btn(t("m_verify"), "", () -> {
            boolean ok;
            try {
                ok = sha256(Base64.getDecoder().decode(s(d, "orig"))).equals(s(d, "hash"));
            } catch (IllegalArgumentException e) {
                ok = false;
            }
            toast(t(ok ? "verify_ok" : "verify_fail"), ok ? "ok" : "err");
        }));
        if (parsed != null) {
            buttons.add(btn(t("m_print"), "", () -> printInvoice(parsed)));
        }
        buttons.add(btn(t("m_dl"), "pri", () -> {
            try {
                if (saveFile(s(d, "fileName"), Base64.getDecoder().decode(s(d, "orig")))) {
                    toast(t("saved"), "ok");
                }
            } catch (IllegalArgumentException e) {
                toast(t("verify_fail"), "err");
            }
        }));
        buttons.add(btn(t("m_close"), "", () -> dialog.dispose()));
        showDialog(s(d, "number") + " · " + s(d, "partner"), tabs, buttons);
    }

    /* ---------- Settings ---------- */
    static final String[][] PARTY_FIELDS = {{"name", "c_name"}, {"street", "c_street"}, {"zip", "c_zip"}, {"city", "c_city"},
        {"vatId", "c_vat"}, {"email", "c_email"}, {"contact", "c_contact"}, {"phone", "c_phone"}, {"iban", "c_iban"}, {"bic", "c_bic"}};
    static String editId;
    static Map<String, Object> editMap;

    static void startEdit(String id) {
        editId = id;
        Map<String, Object> c = contact(id);
        editMap = c == null ? map("country", "DE") : new LinkedHashMap<>(c);
    }

    static Component viewSettings() {
        Map<String, Object> c = obj(S, "company");
        Wrap status = muted(companyStatus());
        JPanel grid = box(new Grid(16, 230, 1, 1, 1));
        List<String[]> fields = new ArrayList<>(Arrays.asList(PARTY_FIELDS));
        fields.add(5, new String[] {"taxNo", "c_taxno"});
        fields.add(new String[] {"turnover", "c_turn"});
        for (String[] f : fields) {
            JTextField in = input(s(c, f[0]), v -> {
                c.put(f[0], v.trim());
                status.text = companyStatus();
                status.repaint();
                saveSoon();
            });
            if ("turnover".equals(f[0])) {
                in.setToolTipText(t("ph_turn"));
            }
            grid.add(field(t(f[1]), in));
        }

        Card partners = card(box(new Grid(12, 0, 1, -200), heading(t("partners")), btn("+ " + t("p_new"), "pri", () -> {
            startEdit("new");
            render();
        })));
        if (editId != null) {
            partners.add(partnerForm());
        }
        for (Map<String, Object> p : list(S, "contacts")) {
            partners.add(partnerItem(p));
        }

        Card backup = card(heading(t("backup")),
            flow(FlowLayout.LEFT, btn(t("export"), "", EInvoiceApp::exportBackup),
                btn(t("import"), "", EInvoiceApp::importBackup), btn(t("reset"), "danger", EInvoiceApp::reset)),
            muted(t("storage_note")));
        return new Page(card(heading(t("company")), grid, status), partners, backup);
    }

    static String companyStatus() {
        Map<String, Object> c = obj(S, "company");
        return (vatOk(s(c, "vatId")) ? "✓ " : "✕ ") + t("c_vat") + "  ·  " + (ibanOk(s(c, "iban")) ? "✓ " : "✕ ") + "IBAN";
    }

    static Component partnerForm() {
        Map<String, Object> m = editMap;
        JPanel grid = box(new Grid(16, 220, 1, 1, 1));
        List<String[]> fields = new ArrayList<>(Arrays.asList(PARTY_FIELDS));
        fields.add(new String[] {"buyerRef", "p_ref"});
        for (String[] f : fields) {
            grid.add(field(t(f[1]), input(s(m, f[0]), v -> m.put(f[0], v.trim()))));
        }
        return new Card(vbox(14), new Color(0xfcfbf8), LINE, 16,
            text(t("new".equals(editId) ? "p_new" : "p_edit"), 15, Font.BOLD, INK), grid,
            flow(FlowLayout.RIGHT, btn(t("cancel"), "", () -> {
                editId = null;
                render();
            }), btn(t("save"), "pri", EInvoiceApp::savePartner)));
    }

    static void savePartner() {
        if (s(editMap, "name").isBlank()) {
            toast(t("c_name") + " ?", "err");
            return;
        }
        Map<String, Object> existing = contact(editId);
        if (existing != null) {
            existing.putAll(editMap);
        } else {
            editMap.put("id", uid());
            list(S, "contacts").add(editMap);
            Map<String, Object> d = obj(S, "draft");
            if (d != null && contact(s(d, "partnerId")) == null) {
                d.put("partnerId", s(editMap, "id"));
                d.put("buyerRef", s(editMap, "buyerRef"));
            }
        }
        editId = null;
        boolean ok = save();
        render();
        if (ok) {
            toast(t("saved"), "ok");
        }
    }

    static Component partnerItem(Map<String, Object> p) {
        String name = or(s(p, "name"), "?");
        return new Card(new Grid(12, 0, -42, 1, -250), Color.WHITE, LINE, 12,
            new Tile(name.substring(0, 1), null, new Color(0x8a6100), ACCENT_SOFT, 16),
            box(vbox(3), text(name, 14, Font.BOLD, INK), muted((s(p, "zip") + " " + s(p, "city")).trim() + " · "
                + or(s(p, "vatId"), "–") + " · " + or(s(p, "email"), "–"))),
            flow(FlowLayout.RIGHT, btn(t("edit"), "", () -> {
                startEdit(s(p, "id"));
                render();
            }), btn(t("del"), "danger", () -> {
                if (confirm(t("del_q"))) {
                    list(S, "contacts").removeIf(x -> x == p);
                    if (s(p, "id").equals(editId)) {
                        editId = null;
                    }
                    saveSoon();
                    render();
                }
            })));
    }

    static void exportBackup() {
        if (saveFile("e-rechnung-backup-" + LocalDate.now() + ".json", Json.toJson(S).getBytes(StandardCharsets.UTF_8))) {
            toast(t("saved"), "ok");
        }
    }

    static void importBackup() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("JSON", "json"));
        if (fc.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Map<String, Object> in;
        try {
            in = fromJson(Files.readString(fc.getSelectedFile().toPath()));
        } catch (IOException e) {
            toast(t("err_file"), "err");
            return;
        } catch (RuntimeException e) {
            toast(t("err_backup"), "err");
            return;
        }
        if (!confirm(t("import_q"))) {
            return;
        }
        S = in;
        editId = null;
        boolean ok = save();
        render();
        if (ok) {
            toast(t("imported"), "ok");
        }
    }

    static void reset() {
        if (confirm(t("reset_q"))) {
            S = defaults();
            pending = null;
            editId = null;
            save();
            render();
        }
    }

    /* ===================== START ===================== */
    static void start() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // The default look and feel is fine.
        }
        load();
        frame = new JFrame();
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                if (dirty) {
                    save();
                }
            }
        });
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics g = img.createGraphics();
        icon("logo", 64, ACCENT).paintIcon(null, g, 0, 0);
        g.dispose();
        frame.setIconImage(img);

        nav = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics gr) {
                Graphics2D q = g2(gr);
                q.setPaint(new GradientPaint(0, 0, BRAND2, getWidth(), getHeight(), new Color(0x147068)));
                q.fillRect(0, 0, getWidth(), getHeight());
                q.dispose();
            }
        };
        nav.setPreferredSize(new Dimension(236, 100));
        nav.setBorder(new EmptyBorder(20, 14, 16, 14));
        header = box(new BorderLayout());
        header.setBorder(new EmptyBorder(18, 26, 12, 22));
        footer = box(new BorderLayout());
        footer.setBorder(new EmptyBorder(8, 26, 10, 22));
        scroll = scroller(new JPanel());

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(BG);
        main.add(header, BorderLayout.NORTH);
        main.add(scroll, BorderLayout.CENTER);
        main.add(footer, BorderLayout.SOUTH);
        frame.add(nav, BorderLayout.WEST);
        frame.add(main, BorderLayout.CENTER);
        frame.setMinimumSize(new Dimension(960, 600));
        frame.setSize(1260, 840);
        frame.setLocationRelativeTo(null);
        render();
        frame.setVisible(true);
        new Timer(1000, e -> tick()).start();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(EInvoiceApp::start);
    }
}
