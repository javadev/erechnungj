/*
 * MIT License
 * Copyright (c) 2026 Valentyn Kolesnikov <0009-0003-9608-3364@orcid.org>
 *
 * Swing port of the "E-Rechnung" HTML application.
 * Requires Java 17+
 */
package com.github.erechnungj;

import static org.junit.Assert.*;

import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import javax.swing.*;
import javax.swing.Timer;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

public class EInvoiceAppTest {

    /** Must be set before EInvoiceApp is initialised: the app derives its data folder from user.home. */
    static final Path HOME;

    static {
        try {
            HOME = Files.createTempDirectory("einvoice-test");
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        System.setProperty("user.home", HOME.toString());
    }

    /* ===================== SETUP ===================== */
    @BeforeClass
    public static void usesTemporaryHome() {
        assertTrue("Tests must never touch real data", EInvoiceApp.DIR.startsWith(HOME));
    }

    @Before
    public void reset() throws Exception {
        stopTimers();
        if (Files.isDirectory(EInvoiceApp.DIR)) {
            try (Stream<Path> files = Files.list(EInvoiceApp.DIR)) {
                for (Path p : files.toList()) {
                    Files.delete(p);
                }
            }
        }
        edt(() -> {
            EInvoiceApp.S = EInvoiceApp.defaults();
            EInvoiceApp.pending = null;
            EInvoiceApp.editId = null;
            EInvoiceApp.editMap = null;
            EInvoiceApp.dirty = false;
        });
    }

    @After
    public void stopTimers() throws Exception {
        edt(() -> {
            if (EInvoiceApp.saveTimer != null) {
                EInvoiceApp.saveTimer.stop();
            }
            EInvoiceApp.hideToast();
        });
    }

    /* ===================== HELPERS ===================== */
    interface Action {
        void run() throws Exception;
    }

    static void edt(Action a) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    a.run();
                } catch (Throwable e) {
                    error.set(e);
                }
            });
        } catch (InvocationTargetException e) {
            throw new AssertionError(e.getCause());
        }
        if (error.get() != null) {
            throw new AssertionError(error.get().toString(), error.get());
        }
    }

    static void waitFor(BooleanSupplier condition) throws Exception {
        long end = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < end) {
            boolean[] ok = new boolean[1];
            edt(() -> ok[0] = condition.getAsBoolean());
            if (ok[0]) {
                return;
            }
            Thread.sleep(30);
        }
        fail("Timed out");
    }

    /** Starts the real window once; UI tests are skipped without a display. */
    static void ui(String view) throws Exception {
        Assume.assumeFalse("No display", GraphicsEnvironment.isHeadless());
        if (EInvoiceApp.frame == null) {
            EInvoiceApp.main(new String[0]);
            edt(() -> { });
        }
        edt(() -> EInvoiceApp.go(view));
        edt(() -> { });
    }

    /** Runs an action that opens modal dialogs and handles them in the given order. */
    @SafeVarargs
    static void withDialogs(Action open, Consumer<JDialog>... handlers) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        Deque<Consumer<JDialog>> queue = new ArrayDeque<>(Arrays.asList(handlers));
        Set<Window> seen = new HashSet<>();
        edt(() -> {
            Timer timer = new Timer(60, null);
            timer.setCoalesce(false); // keep firing while a nested dialog is open
            timer.addActionListener(e -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing() && seen.add(d)) {
                        try {
                            if (queue.isEmpty()) {
                                throw new AssertionError("Unexpected dialog: " + d.getTitle());
                            }
                            queue.removeFirst().accept(d);
                        } catch (Throwable x) {
                            error.compareAndSet(null, x);
                            d.dispose();
                        }
                        return;
                    }
                }
            });
            timer.start();
            try {
                open.run();
            } finally {
                timer.stop();
            }
        });
        if (error.get() != null) {
            throw new AssertionError(error.get().toString(), error.get());
        }
        assertTrue("Expected dialog did not open", queue.isEmpty());
    }

    static Consumer<JDialog> choose(File f) {
        return d -> {
            JFileChooser fc = all(d, JFileChooser.class).get(0);
            fc.setSelectedFile(f);
            fc.approveSelection();
        };
    }

    static Consumer<JDialog> cancelChooser() {
        return d -> all(d, JFileChooser.class).get(0).cancelSelection();
    }

    static Consumer<JDialog> answer(int option) {
        return d -> all(d, JOptionPane.class).get(0).setValue(option);
    }

    static <T extends Component> List<T> all(Container root, Class<T> type) {
        List<T> r = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) {
                r.add(type.cast(c));
            }
            if (c instanceof Container k) {
                r.addAll(all(k, type));
            }
        }
        return r;
    }

    static Container page() {
        return EInvoiceApp.scroll.getViewport();
    }

    static void click(Container root, String text) {
        for (AbstractButton b : all(root, AbstractButton.class)) {
            if (text.equals(b.getText())) {
                b.doClick(0);
                return;
            }
        }
        fail("No button: " + text);
    }

    static JTextField fieldWith(String value) {
        for (JTextField f : all(page(), JTextField.class)) {
            if (value.equals(f.getText())) {
                return f;
            }
        }
        throw new AssertionError("No field with: " + value);
    }

    static String texts(Container root) {
        StringBuilder b = new StringBuilder();
        for (EInvoiceApp.Wrap w : all(root, EInvoiceApp.Wrap.class)) {
            b.append(w.text).append('\n');
        }
        return b.toString();
    }

    static void mouseClick(Component c) {
        MouseEvent e = new MouseEvent(c, MouseEvent.MOUSE_CLICKED, 0, 0, 1, 1, 1, false);
        for (MouseListener l : c.getMouseListeners()) {
            l.mouseClicked(e);
        }
    }

    static void bd(String expected, BigDecimal actual) {
        assertEquals(expected + " <> " + actual, 0, new BigDecimal(expected).compareTo(actual));
    }

    static void fails(String key, Action a) throws Exception {
        try {
            a.run();
        } catch (IllegalArgumentException e) {
            assertEquals(key, e.getMessage());
            return;
        }
        fail("Expected " + key);
    }

    static String t(String key, String... kv) {
        return EInvoiceApp.t(key, kv);
    }

    static Map<String, Object> company() {
        return EInvoiceApp.obj(EInvoiceApp.S, "company");
    }

    static List<Map<String, Object>> docs() {
        return EInvoiceApp.list(EInvoiceApp.S, "docs");
    }

    static List<Map<String, Object>> contacts() {
        return EInvoiceApp.list(EInvoiceApp.S, "contacts");
    }

    static Map<String, Object> line(String name, String qty, String price, String vat) {
        return EInvoiceApp.map("name", name, "qty", qty, "unit", "C62", "price", price, "vat", vat);
    }

    @SafeVarargs
    static Map<String, Object> draft(String type, Map<String, Object>... lines) {
        Map<String, Object> d = EInvoiceApp.map("type", type, "partnerId", contacts().get(0).get("id"),
            "number", "RE-1", "issueDate", "2026-03-01", "deliveryDate", "2026-02-28", "dueDate", "2026-03-15",
            "buyerRef", "REF", "note", "Hinweis", "lines", new ArrayList<>(Arrays.asList(lines)));
        EInvoiceApp.S.put("draft", d);
        return d;
    }

    static Map<String, Object> goodDraft() {
        return draft("380", line("Beratung", "2", "10,005", "19"), line("Buch", "3", "1", "7"));
    }

    static String xml(Map<String, Object> d) {
        return EInvoiceApp.genCII(d, EInvoiceApp.seller(d), EInvoiceApp.buyer(d), EInvoiceApp.notes(d));
    }

    static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    static byte[] pdf(String dict, byte[] stream) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(utf8("%PDF-1.7\n1 0 obj\n<</Length 5>>\nstream\nhello\nendstream\nendobj\n2 0 obj\n" + dict + "\nstream\n"));
        o.write(stream);
        o.write(utf8("\nendstream\nendobj\n%%EOF"));
        return o.toByteArray();
    }

    static byte[] deflate(byte[] b) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try (DeflaterOutputStream z = new DeflaterOutputStream(o)) {
            z.write(b);
        }
        return o.toByteArray();
    }

    static Map<String, Object> archivedDoc(String dir) {
        String x = xml(goodDraft());
        byte[] b = utf8(x);
        Map<String, Object> d = EInvoiceApp.map("id", "d1", "dir", dir, "type", "380", "number", "RE-1",
            "issueDate", "2026-03-01", "partner", "Partner", "gross", new BigDecimal("27.02"), "currency", "EUR",
            "xml", x, "orig", java.util.Base64.getEncoder().encodeToString(b), "fileName", "RE-1.xml",
            "hash", EInvoiceApp.sha256(b), "source", "XRechnung CII", "storedAt", "2026-03-01T10:00:00Z",
            "retainUntil", "2034-12-31");
        docs().add(d);
        return d;
    }

    /* ===================== I18N ===================== */
    static Set<String> placeholders(String s) {
        Set<String> r = new TreeSet<>();
        Matcher m = Pattern.compile("\\{\\w+}").matcher(s);
        while (m.find()) {
            r.add(m.group());
        }
        return r;
    }

    @Test
    public void translationsAreComplete() {
        EInvoiceApp.I18N.forEach((k, v) -> {
            assertEquals(k, 3, v.length);
            for (String x : v) {
                assertFalse(k, x.isBlank());
                assertEquals(k, placeholders(v[0]), placeholders(x));
            }
        });
        for (String v : EInvoiceApp.VIEWS) {
            assertTrue(EInvoiceApp.I18N.containsKey("nav_" + v) && EInvoiceApp.I18N.containsKey("t_" + v));
        }
        for (String u : EInvoiceApp.UNITS) {
            assertTrue(EInvoiceApp.I18N.containsKey("u_" + u));
        }
    }

    @Test
    public void translates() {
        assertEquals("E-Rechnung", t("app"));
        EInvoiceApp.S.put("lang", "en");
        assertEquals("E-Invoice", t("app"));
        assertEquals("Line 3 is incomplete or invalid.", t("v_line_inc", "i", "3"));
        assertTrue(t("mail_body", "n", "X").contains("\n"));
        EInvoiceApp.S.put("lang", "uk");
        assertEquals("Е-рахунок", t("app"));
        assertEquals("missing_key", t("missing_key"));
    }

    /* ===================== HELPER FUNCTIONS ===================== */
    @Test
    public void parsesNumbers() {
        bd("1234.56", EInvoiceApp.parseNum("1.234,56"));
        bd("1234.5", EInvoiceApp.parseNum(" 1 234.5 "));
        bd("7", EInvoiceApp.parseNum(7));
        assertNull(EInvoiceApp.parseNum("abc"));
        assertNull(EInvoiceApp.parseNum(""));
        assertNull(EInvoiceApp.parseNum(null));
        bd("0", EInvoiceApp.num("abc"));
        bd("1.01", EInvoiceApp.r2(new BigDecimal("1.005")));
    }

    @Test
    public void formatsDecimals() {
        assertEquals("1.50", EInvoiceApp.dec(new BigDecimal("1.5"), 2, 4));
        assertEquals("0.472", EInvoiceApp.dec(new BigDecimal("0.4720"), 2, 4));
        assertEquals("100", EInvoiceApp.dec(new BigDecimal("100.00"), 0, 4));
        assertEquals("1,50", EInvoiceApp.nfmt(new BigDecimal("1.5"), 2));
        assertTrue(EInvoiceApp.money(new BigDecimal("1234.5"), "EUR").contains("1.234,50"));
        assertTrue(EInvoiceApp.money(BigDecimal.ONE, "").contains("€"));
        assertEquals("1,00", EInvoiceApp.money(BigDecimal.ONE, "invalid"));
        EInvoiceApp.S.put("lang", "en");
        assertTrue(EInvoiceApp.money(new BigDecimal("1234.5"), null).contains("1,234.50"));
        EInvoiceApp.S.put("lang", "uk");
        assertEquals("uk", EInvoiceApp.loc().getLanguage());
    }

    @Test
    public void handlesDates() {
        for (String x : new String[] {"5.3.2026", "05/03/2026", "2026-03-05"}) {
            assertEquals("2026-03-05", EInvoiceApp.parseDate(x));
        }
        assertEquals("", EInvoiceApp.parseDate("31.02.2026"));
        assertEquals("", EInvoiceApp.parseDate("x"));
        assertEquals("05.03.2026", EInvoiceApp.fmtDate("2026-03-05"));
        assertEquals("–", EInvoiceApp.fmtDate(""));
        assertEquals("–", EInvoiceApp.fmtDate(null));
        assertEquals("raw", EInvoiceApp.fmtDate("raw"));
        EInvoiceApp.S.put("lang", "en");
        assertEquals("05/03/2026", EInvoiceApp.fmtDate("2026-03-05"));
        assertEquals("2026-03-05", EInvoiceApp.fromD8("20260305"));
        assertEquals("x", EInvoiceApp.fromD8("x"));
        assertNull(EInvoiceApp.isoDate(null));
        assertEquals("2034-12-31", EInvoiceApp.retainUntil("2026-03-05"));
        assertEquals((LocalDate.now().getYear() + 8) + "-12-31", EInvoiceApp.retainUntil(""));
    }

    @Test
    public void validatesIds() {
        assertTrue(EInvoiceApp.vatOk("de 123456789"));
        assertFalse(EInvoiceApp.vatOk("DE12345678"));
        assertTrue(EInvoiceApp.ibanOk("DE89 3704 0044 0532 0130 00"));
        assertFalse(EInvoiceApp.ibanOk("DE88 3704 0044 0532 0130 00"));
        assertFalse(EInvoiceApp.ibanOk(""));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", EInvoiceApp.sha256(utf8("abc")));
        assertEquals("b", EInvoiceApp.or(" ", "b"));
        assertEquals("a", EInvoiceApp.or("a", "b"));
        assertEquals("a%20%26%C3%A4", EInvoiceApp.enc("a &ä"));
        assertEquals(12, EInvoiceApp.uid().length());
    }

    /* ===================== STATE ===================== */
    @Test
    public void mapHelpersAreNullSafe() {
        Map<String, Object> m = EInvoiceApp.map("a", 1, "n", null);
        assertEquals("1", EInvoiceApp.s(m, "a"));
        assertEquals("", EInvoiceApp.s(m, "n"));
        assertEquals("", EInvoiceApp.s(null, "a"));
        assertNull(EInvoiceApp.obj(m, "a"));
        EInvoiceApp.list(m, "l").add(EInvoiceApp.map());
        assertEquals(1, EInvoiceApp.list(m, "l").size());
    }

    @Test
    public void savesAndLoads() {
        company().put("name", "Ünï \"GmbH\"\nжито");
        archivedDoc("out");
        assertTrue(EInvoiceApp.save());
        EInvoiceApp.S = EInvoiceApp.defaults();
        EInvoiceApp.load();
        assertEquals("Ünï \"GmbH\"\nжито", EInvoiceApp.s(company(), "name"));
        assertEquals(1, docs().size());
        bd("27.02", EInvoiceApp.num(docs().get(0).get("gross")));
        assertEquals("RE-1", EInvoiceApp.s(EInvoiceApp.draft(), "number"));
    }

    @Test
    public void loadsDefaultsWithoutFile() {
        EInvoiceApp.S.put("lang", "en");
        EInvoiceApp.load();
        assertEquals("de", EInvoiceApp.s(EInvoiceApp.S, "lang"));
    }

    @Test
    public void keepsUnreadableFile() throws Exception {
        Files.createDirectories(EInvoiceApp.DIR);
        Files.writeString(EInvoiceApp.FILE, "{broken");
        EInvoiceApp.load();
        assertEquals(2, contacts().size());
        assertFalse(Files.exists(EInvoiceApp.FILE));
        try (Stream<Path> f = Files.list(EInvoiceApp.DIR)) {
            assertTrue(f.anyMatch(p -> p.getFileName().toString().startsWith("state.unreadable-")));
        }
    }

    @Test
    public void checksBackupContent() throws Exception {
        fails("err_backup", () -> EInvoiceApp.fromJson("{\"a\":1}"));
        Map<String, Object> m = EInvoiceApp.fromJson(
            "{\"lang\":\"xx\",\"view\":\"xx\",\"company\":{\"name\":\"A\"},\"docs\":[],\"contacts\":[]}");
        assertEquals("de", EInvoiceApp.s(m, "lang"));
        assertEquals("dash", EInvoiceApp.s(m, "view"));
        assertEquals("A", EInvoiceApp.s(EInvoiceApp.obj(m, "company"), "name"));
    }

    @Test
    public void reportsSaveFailure() throws Exception {
        Files.createDirectories(EInvoiceApp.DIR.resolve("state.json.tmp"));
        edt(() -> assertFalse(EInvoiceApp.save()));
    }

    @Test
    public void savesDelayed() throws Exception {
        edt(EInvoiceApp::saveSoon);
        waitFor(() -> !EInvoiceApp.dirty);
        assertTrue(Files.exists(EInvoiceApp.FILE));
    }

    /* ===================== CALCULATION, DRAFT, VALIDATION ===================== */
    @Test
    public void calculatesTotals() {
        Map<String, Object> d = goodDraft();
        EInvoiceApp.list(d, "lines").add(line("", "1", "99", "19")); // ignored: incomplete
        EInvoiceApp.Totals x = EInvoiceApp.calc(d);
        bd("23.01", x.net());
        bd("4.01", x.tax());
        bd("27.02", x.gross());
        assertEquals(2, x.groups().size());
        bd("19", x.groups().get(0).rate());
        bd("3.80", x.groups().get(0).amount());
        bd("0", EInvoiceApp.calc(draft("380")).gross());
    }

    @Test
    public void checksLines() {
        assertTrue(EInvoiceApp.lineOk(line("a", "1", "0", "19")));
        assertFalse(EInvoiceApp.lineOk(line(" ", "1", "1", "19")));
        assertFalse(EInvoiceApp.lineOk(line("a", "0", "1", "19")));
        assertFalse(EInvoiceApp.lineOk(line("a", "1", "abc", "19")));
        assertFalse(EInvoiceApp.lineOk(line("a", "1", "-1", "19")));
    }

    @Test
    public void createsDraft() {
        Map<String, Object> d = EInvoiceApp.draft();
        assertSame(d, EInvoiceApp.draft());
        assertEquals("MILCH-2026", d.get("buyerRef"));
        int y = LocalDate.now().getYear();
        assertEquals("RE-" + y + "-0001", d.get("number"));
        assertEquals("GS-" + y + "-0001", EInvoiceApp.nextNumber("389"));
        assertEquals("KR-" + y + "-0001", EInvoiceApp.nextNumber("381"));
        EInvoiceApp.S.put("draft", null);
        contacts().clear();
        assertEquals("", EInvoiceApp.draft().get("partnerId"));
    }

    @Test
    public void swapsPartiesForSelfBilling() {
        Map<String, Object> d = goodDraft();
        assertSame(company(), EInvoiceApp.seller(d));
        assertSame(contacts().get(0), EInvoiceApp.buyer(d));
        assertEquals(List.of("Hinweis"), EInvoiceApp.notes(d));
        d.put("type", "389");
        assertSame(contacts().get(0), EInvoiceApp.seller(d));
        assertSame(company(), EInvoiceApp.buyer(d));
        assertEquals(List.of("Gutschrift", "Hinweis"), EInvoiceApp.notes(d));
    }

    @Test
    public void validatesDraft() {
        assertEquals(List.of(), EInvoiceApp.validate(goodDraft()));

        Map<String, Object> d = draft("380", line("a", "1", "", "19"));
        d.put("partnerId", "?");
        d.put("number", "");
        d.put("issueDate", "");
        for (String k : new String[] {"name", "vatId", "iban", "email", "phone", "street"}) {
            company().put(k, "");
        }
        List<String> e = EInvoiceApp.validate(d);
        for (String k : new String[] {"v_company", "v_partner", "v_number", "v_dates", "v_lines"}) {
            assertTrue(k, e.contains(t(k)));
        }
        for (String k : new String[] {"v_vat", "v_iban", "v_email", "v_phone", "v_addr"}) {
            assertTrue(k, e.contains(t(k, "n", "?")));
        }
        assertTrue(e.contains(t("v_line_inc", "i", "1")));
    }

    @Test
    public void validatesBuyerAndDuplicates() {
        archivedDoc("out");
        contacts().get(0).put("email", "");
        contacts().get(0).put("city", "");
        List<String> e = EInvoiceApp.validate(goodDraft());
        String n = EInvoiceApp.s(contacts().get(0), "name");
        assertEquals(List.of(t("v_email", "n", n), t("v_addr", "n", n), t("v_dup")), e);
    }

    /* ===================== XML ===================== */
    @Test
    public void ciiRoundTrip() {
        Map<String, Object> d = goodDraft();
        EInvoiceApp.list(d, "lines").add(line("A & B <\"x\">", "1.5", "0.4725", "0"));
        company().put("taxNo", "12/345");
        company().put("bic", "cobadeffxxx");
        String x = xml(d);
        assertTrue(x.contains("schemeID=\"FC\">12/345<"));
        assertTrue(x.contains("<ram:BICID>COBADEFFXXX<"));
        assertTrue(x.contains("<ram:ExemptionReason>Steuerbefreit<"));
        assertTrue(x.contains("Zahlbar bis 15.03.2026 ohne Abzug."));
        EInvoiceApp.Inv p = EInvoiceApp.parseXml(x);
        assertEquals("UN/CEFACT CII", p.format);
        assertEquals("RE-1", p.number);
        assertEquals("380", p.type);
        assertEquals("2026-03-01", p.issueDate);
        assertEquals("2026-02-28", p.deliveryDate);
        assertEquals("2026-03-15", p.dueDate);
        assertEquals("EUR", p.currency);
        assertEquals("DE89370400440532013000", p.iban);
        assertEquals(List.of("Hinweis"), p.notes);
        assertEquals("DE123456789", p.seller.get("vatId"));
        assertEquals("Molkerei Elbtal eG", p.buyer.get("name"));
        assertEquals("e-rechnung@molkerei-elbtal.de", p.buyer.get("email"));
        assertEquals(3, p.lines.size());
        assertEquals("A & B <\"x\">", p.lines.get(2).name());
        bd("0.4725", p.lines.get(2).price());
        bd("0.71", p.lines.get(2).net());
        bd("27.73", p.grand);
        assertTrue(EInvoiceApp.checkParsed(p).stream().allMatch(EInvoiceApp.Check::ok));
    }

    @Test
    public void ciiWithoutOptionalData() {
        Map<String, Object> d = goodDraft();
        d.put("dueDate", "");
        d.put("buyerRef", "");
        d.put("deliveryDate", "");
        d.put("note", "");
        contacts().get(0).put("street", "");
        contacts().get(0).put("vatId", "");
        String x = xml(d);
        assertTrue(x.contains("Zahlbar sofort ohne Abzug."));
        assertTrue(x.contains("<ram:BuyerReference>RE-1<"));
        assertFalse(x.contains("DueDateDateTime"));
        assertFalse(x.contains("IncludedNote"));
        EInvoiceApp.Inv p = EInvoiceApp.parseXml(x);
        assertEquals("2026-03-01", p.deliveryDate);
        assertEquals("", p.dueDate);
        assertEquals("", p.buyer.get("vatId"));
        assertEquals("", p.buyer.get("street"));
        assertEquals("a", EInvoiceApp.Xml.esc("a\u0001"));
    }

    static String ubl(boolean credit) {
        String n = credit ? "CreditNote" : "Invoice";
        String q = credit ? "CreditedQuantity" : "InvoicedQuantity";
        String party = "<cac:Party><cbc:EndpointID>%s@x.de</cbc:EndpointID>"
            + "<cac:PartyName><cbc:Name>%s</cbc:Name></cac:PartyName><cac:PostalAddress><cbc:StreetName>Weg 1</cbc:StreetName>"
            + "<cbc:CityName>Bonn</cbc:CityName><cbc:PostalZone>53111</cbc:PostalZone><cac:Country><cbc:IdentificationCode>DE"
            + "</cbc:IdentificationCode></cac:Country></cac:PostalAddress><cac:PartyTaxScheme><cbc:CompanyID>DE111111111"
            + "</cbc:CompanyID></cac:PartyTaxScheme></cac:Party>";
        return "<" + n + " xmlns=\"urn:oasis:names:specification:ubl:schema:xsd:" + n + "-2\" xmlns:cac=\"urn:cac\" xmlns:cbc=\"urn:cbc\">"
            + "<cbc:CustomizationID>urn:cen.eu:en16931:2017</cbc:CustomizationID><cbc:ID>U-1</cbc:ID>"
            + "<cbc:IssueDate>2026-01-02</cbc:IssueDate>"
            + "<cbc:" + n + "TypeCode>" + (credit ? "381" : "380") + "</cbc:" + n + "TypeCode><cbc:Note>Hallo</cbc:Note>"
            + "<cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>"
            + "<cac:AccountingSupplierParty>" + party.formatted("s", "Seller") + "</cac:AccountingSupplierParty>"
            + "<cac:AccountingCustomerParty>" + party.formatted("b", "Buyer") + "</cac:AccountingCustomerParty>"
            + "<cac:Delivery><cbc:ActualDeliveryDate>2026-01-01</cbc:ActualDeliveryDate></cac:Delivery>"
            + "<cac:PaymentMeans><cbc:PaymentDueDate>2026-02-01</cbc:PaymentDueDate><cac:PayeeFinancialAccount>"
            + "<cbc:ID>DE89370400440532013000</cbc:ID></cac:PayeeFinancialAccount></cac:PaymentMeans>"
            + "<cac:TaxTotal><cbc:TaxAmount>1.90</cbc:TaxAmount><cac:TaxSubtotal><cbc:TaxableAmount>10</cbc:TaxableAmount>"
            + "<cbc:TaxAmount>1.90</cbc:TaxAmount><cac:TaxCategory><cbc:Percent>19</cbc:Percent></cac:TaxCategory>"
            + "</cac:TaxSubtotal></cac:TaxTotal><cac:LegalMonetaryTotal><cbc:LineExtensionAmount>10</cbc:LineExtensionAmount>"
            + "<cbc:TaxExclusiveAmount>10</cbc:TaxExclusiveAmount><cbc:TaxInclusiveAmount>11.90</cbc:TaxInclusiveAmount>"
            + "<cbc:PayableAmount>5.90</cbc:PayableAmount></cac:LegalMonetaryTotal>"
            + "<cac:" + n + "Line><cbc:" + q + " unitCode=\"KGM\">2</cbc:" + q + "><cbc:LineExtensionAmount>10</cbc:LineExtensionAmount>"
            + "<cac:Item><cbc:Name>Milch</cbc:Name><cac:ClassifiedTaxCategory><cbc:Percent>19</cbc:Percent>"
            + "</cac:ClassifiedTaxCategory></cac:Item><cac:Price><cbc:PriceAmount>5</cbc:PriceAmount></cac:Price></cac:" + n + "Line>"
            + "</" + n + ">";
    }

    @Test
    public void parsesUbl() {
        for (boolean credit : new boolean[] {false, true}) {
            EInvoiceApp.Inv p = EInvoiceApp.parseXml(ubl(credit));
            assertEquals("OASIS UBL 2.1", p.format);
            assertEquals(credit ? "381" : "380", p.type);
            assertEquals("U-1", p.number);
            assertEquals("Seller", p.seller.get("name"));
            assertEquals("b@x.de", p.buyer.get("email"));
            assertEquals("53111", p.seller.get("zip"));
            assertEquals("2026-02-01", p.dueDate);
            assertEquals("2026-01-01", p.deliveryDate);
            assertEquals(List.of("Hallo"), p.notes);
            assertEquals("KGM", p.lines.get(0).unit());
            bd("2", p.lines.get(0).qty());
            bd("5.90", p.payable);
            assertTrue(EInvoiceApp.checkParsed(p).stream().allMatch(EInvoiceApp.Check::ok));
        }
    }

    @Test
    public void rejectsInvalidXml() throws Exception {
        for (String x : new String[] {"", "<a>", "<other/>", "<!DOCTYPE a [<!ENTITY e 'x'>]><Invoice>&e;</Invoice>"}) {
            fails("err_xml", () -> EInvoiceApp.parseXml(x));
        }
    }

    @Test
    public void emptyInvoicesFailChecks() {
        for (String root : new String[] {"Invoice", "CreditNote", "CrossIndustryInvoice"}) {
            EInvoiceApp.Inv p = EInvoiceApp.parseXml("<" + root + "/>");
            assertEquals("EUR", p.currency);
            assertEquals("", p.number);
            assertFalse(EInvoiceApp.checkParsed(p).get(1).ok());
        }
    }

    @Test
    public void detectsInconsistentInvoice() {
        EInvoiceApp.Inv p = EInvoiceApp.parseXml(xml(goodDraft()));
        p.lineTotal = p.lineTotal.add(BigDecimal.ONE);
        p.tax = p.tax.add(BigDecimal.ONE);
        p.number = "";
        p.profile = "other";
        assertTrue(EInvoiceApp.checkParsed(p).stream().noneMatch(EInvoiceApp.Check::ok));
    }

    /* ===================== PDF & ENCODING ===================== */
    @Test
    public void extractsXmlFromLaterPdfStreams() throws Exception {
        String x = xml(goodDraft());
        assertEquals(x.trim(), EInvoiceApp.xmlFromPdf(pdf("<</Filter /FlateDecode>>", deflate(utf8(x)))));
        assertEquals(x.trim(), EInvoiceApp.xmlFromPdf(pdf("<</Type /EmbeddedFile>>", utf8(x))));
        assertNull(EInvoiceApp.xmlFromPdf(pdf("<</Filter /DCTDecode>>", utf8(x))));
        assertNull(EInvoiceApp.xmlFromPdf(pdf("<</Filter /FlateDecode>>", utf8("not compressed"))));
        assertNull(EInvoiceApp.xmlFromPdf(utf8("%PDF 1 0 obj <<>>\nstream\nunfinished")));
        assertNull(EInvoiceApp.xmlFromPdf(new byte[0]));
    }

    @Test
    public void decodesXml() {
        assertEquals("<ä/>", EInvoiceApp.decodeXml(utf8("\uFEFF<ä/>")));
        String latin = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><a>ä</a>";
        assertEquals(latin, EInvoiceApp.decodeXml(latin.getBytes(StandardCharsets.ISO_8859_1)));
        String unknown = "<?xml version=\"1.0\" encoding=\"x-nope\"?><a>ä</a>";
        assertEquals(unknown, EInvoiceApp.decodeXml(utf8(unknown)));
    }

    @Test
    public void readsInvoiceFiles() throws Exception {
        byte[] x = utf8(xml(goodDraft()));
        EInvoiceApp.Pending p = EInvoiceApp.readInvoice("a.xml", x);
        assertFalse(p.fromPdf());
        assertArrayEquals(x, p.orig());
        assertEquals(EInvoiceApp.sha256(x), p.hash());
        assertTrue(EInvoiceApp.readInvoice("noextension", pdf("<<>>", x)).fromPdf());
        fails("err_noxml", () -> EInvoiceApp.readInvoice("A.PDF", utf8("%PDF")));
        fails("err_xml", () -> EInvoiceApp.readInvoice("a.xml", utf8("text")));
    }

    /* ===================== LAYOUT & PAINTING (no window needed) ===================== */
    static JLabel sized(int h) {
        JLabel l = new JLabel();
        l.setPreferredSize(new Dimension(10, h));
        return l;
    }

    @Test
    public void gridDistributesWidth() {
        JPanel p = EInvoiceApp.box(new EInvoiceApp.Grid(10, 0, -50, 1, 3), sized(20), sized(30), sized(10));
        p.setSize(270, 30);
        p.doLayout();
        assertEquals(new Rectangle(0, 0, 50, 30), p.getComponent(0).getBounds());
        assertEquals(new Rectangle(60, 0, 50, 30), p.getComponent(1).getBounds());
        assertEquals(new Rectangle(120, 0, 150, 30), p.getComponent(2).getBounds());
        assertEquals(new Dimension(270, 30), p.getPreferredSize());
        assertEquals(new Dimension(50, 20), p.getLayout().minimumLayoutSize(p));
    }

    @Test
    public void gridReducesColumns() {
        JPanel p = EInvoiceApp.box(new EInvoiceApp.Grid(10, 100, 1, 1, 1), sized(20), sized(20), sized(20));
        assertEquals(20, EInvoiceApp.hfw(p, 400));
        assertEquals(50, EInvoiceApp.hfw(p, 210));
        assertEquals(80, EInvoiceApp.hfw(p, 100));
        assertEquals(0, EInvoiceApp.hfw(EInvoiceApp.box(EInvoiceApp.vbox(5)), 100));
    }

    @Test
    public void wrapsText() {
        EInvoiceApp.Wrap w = EInvoiceApp.text("one two three\nfour");
        assertEquals(List.of("one two three", "four"), w.lines(5000));
        assertEquals(List.of("one", "two", "three", "four"), w.lines(w.getFontMetrics(w.getFont()).stringWidth("three")));
        String hash = "0123456789".repeat(6);
        List<String> parts = EInvoiceApp.text(hash).lines(80);
        assertTrue(parts.size() > 1);
        assertEquals(hash, String.join("", parts));
        assertTrue(w.getPreferredSize().width > 0);
        assertTrue(w.heightFor(20) > w.heightFor(5000));
    }

    @Test
    public void previewsAndPaintsInvoice() {
        EInvoiceApp.Inv inv = EInvoiceApp.parseXml(ubl(false)); // payable differs from grand total
        for (String lang : EInvoiceApp.LANGS) {
            EInvoiceApp.S.put("lang", lang);
            JPanel p = EInvoiceApp.preview(inv);
            int h = EInvoiceApp.hfw(p, 720);
            p.setSize(720, h);
            EInvoiceApp.layoutTree(p);
            String x = texts(p);
            assertTrue(x.contains("U-1") && x.contains("Milch") && x.contains("Hallo"));
            assertTrue(x.contains(t("payable")));
            assertTrue(x.contains("DE89 3704 0044 0532 0130 00"));
            List<int[]> blocks = new ArrayList<>();
            EInvoiceApp.collect(p, 0, blocks);
            assertFalse(blocks.isEmpty());
            for (int[] b : blocks) {
                assertTrue(b[0] >= 0 && b[1] <= h && b[0] < b[1]);
            }
            BufferedImage img = new BufferedImage(720, h, BufferedImage.TYPE_INT_ARGB);
            p.paint(img.createGraphics());
            assertEquals(Color.WHITE.getRGB(), img.getRGB(360, 8));
        }
        inv.type = "326";
        inv.iban = "";
        inv.dueDate = "";
        inv.notes.clear();
        assertTrue(texts(EInvoiceApp.preview(inv)).contains("326"));
    }

    @Test
    public void paintsIconsAndRing() {
        for (String n : new String[] {"dash", "new", "docs", "inbox", "settings", "send", "lock", "euro", "logo"}) {
            BufferedImage img = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
            Icon i = EInvoiceApp.icon(n, 48, Color.RED);
            assertEquals(48, i.getIconWidth());
            assertEquals(48, i.getIconHeight());
            i.paintIcon(null, img.createGraphics(), 0, 0);
            int[] px = img.getRGB(0, 0, 48, 48, null, 0, 48);
            assertTrue(n, Arrays.stream(px).anyMatch(v -> v != 0));
        }
        EInvoiceApp.Ring r = new EInvoiceApp.Ring();
        r.setSize(150, 150);
        r.progress = 0.5;
        r.paint(new BufferedImage(150, 150, BufferedImage.TYPE_INT_ARGB).createGraphics());
    }

    /* ===================== UI ===================== */
    @Test
    public void rendersEveryViewInEveryLanguage() throws Exception {
        ui("dash");
        archivedDoc("out");
        edt(() -> EInvoiceApp.pending = EInvoiceApp.readInvoice("x.pdf", pdf("<<>>", utf8(ubl(false)))));
        for (String lang : EInvoiceApp.LANGS) {
            for (String v : EInvoiceApp.VIEWS) {
                edt(() -> {
                    EInvoiceApp.S.put("lang", lang);
                    EInvoiceApp.go(v);
                    EInvoiceApp.frame.validate();
                    assertTrue(EInvoiceApp.frame.getTitle().endsWith(t("t_" + v)));
                    Container c = EInvoiceApp.frame.getContentPane();
                    c.paint(new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_ARGB).createGraphics());
                });
            }
        }
    }

    @Test
    public void navigationAndLanguageButtons() throws Exception {
        ui("dash");
        edt(() -> {
            click(EInvoiceApp.nav, t("nav_settings"));
            assertEquals("settings", EInvoiceApp.S.get("view"));
            click(EInvoiceApp.header, "EN");
            assertEquals("en", EInvoiceApp.S.get("lang"));
            click(EInvoiceApp.header, "UA");
            assertEquals("uk", EInvoiceApp.S.get("lang"));
        });
    }

    @Test
    public void dashboard() throws Exception {
        ui("dash");
        edt(() -> {
            assertTrue(texts(page()).contains(t("duty_unknown")));
            company().put("turnover", "800000");
            EInvoiceApp.render();
            assertTrue(texts(page()).contains(t("duty_under")));
            company().put("turnover", "800.000,01");
            EInvoiceApp.render();
            assertTrue(texts(page()).contains(t("duty_over")));
            EInvoiceApp.tick();
            EInvoiceApp.Deadline dl = EInvoiceApp.deadline();
            if (dl == null) {
                assertTrue(texts(page()).contains(t("cd_live")));
            } else {
                assertTrue(EInvoiceApp.ring.progress >= 0 && EInvoiceApp.ring.progress <= 1);
                assertTrue(EInvoiceApp.ring.number.matches("\\d+"));
            }
            click(page(), t("nav_new"));
            assertEquals("new", EInvoiceApp.S.get("view"));
            EInvoiceApp.go("dash");
            click(page(), t("nav_inbox"));
            assertEquals("inbox", EInvoiceApp.S.get("view"));
            archivedDoc("in");
            EInvoiceApp.go("dash");
            click(page(), t("all"));
            assertEquals("docs", EInvoiceApp.S.get("view"));
        });
    }

    @SuppressWarnings("unchecked")
    static void select(String key) {
        for (JComboBox<?> c : all(page(), JComboBox.class)) {
            for (int i = 0; i < c.getItemCount(); i++) {
                if (c.getItemAt(i) instanceof EInvoiceApp.Choice x && x.key().equals(key)) {
                    c.setSelectedIndex(i);
                    return;
                }
            }
        }
        fail("No choice " + key);
    }

    @Test
    public void editsDraft() throws Exception {
        ui("dash");
        goodDraft();
        ui("new");
        Map<String, Object> d = EInvoiceApp.draft();
        edt(() -> {
            assertTrue(texts(page()).contains(t("ready")));
            fieldWith("RE-1").setText("RE-2");
            assertEquals("RE-2", d.get("number"));
            JTextField date = fieldWith("01.03.2026");
            date.setText("31.02.2026");
            assertEquals("", d.get("issueDate"));
            assertEquals(EInvoiceApp.ERR, date.getForeground());
            assertTrue(texts(page()).contains(t("v_dates")));
            date.setText("2.3.2026");
            assertEquals("2026-03-02", d.get("issueDate"));
            select("KGM");
            assertEquals("KGM", EInvoiceApp.list(d, "lines").get(0).get("unit"));
            select("0");
            assertEquals("0", EInvoiceApp.list(d, "lines").get(0).get("vat"));
            click(page(), t("add_line"));
            assertEquals(3, EInvoiceApp.list(d, "lines").size());
            for (int i = 0; i < 3; i++) {
                click(page(), "×");
            }
            assertEquals(1, EInvoiceApp.list(d, "lines").size()); // an empty line always remains
            select("389");
        });
        edt(() -> { });
        edt(() -> {
            assertEquals("389", d.get("type"));
            assertTrue(EInvoiceApp.s(d, "number").startsWith("GS-"));
            assertTrue(texts(page()).contains(t("role_389")));
            contacts().get(1).put("buyerRef", "NEU");
            select(EInvoiceApp.s(contacts().get(1), "id"));
        });
        edt(() -> { });
        edt(() -> {
            assertEquals("NEU", d.get("buyerRef"));
            click(page(), t("discard"));
            assertNotSame(d, EInvoiceApp.draft());
            click(page(), t("f_addp"));
            assertEquals("new", EInvoiceApp.editId);
        });
    }

    @Test
    public void refreshWithoutDraftDoesNothing() throws Exception {
        edt(EInvoiceApp::refreshTotals);
        assertNull(EInvoiceApp.S.get("draft"));
    }

    @Test
    public void xmlPreviewDialog() throws Exception {
        ui("dash");
        goodDraft();
        ui("new");
        withDialogs(() -> click(page(), t("preview_xml")), d -> {
            assertTrue(all(d, JTextPane.class).get(0).getText().contains("CrossIndustryInvoice"));
            click(d, t("m_close"));
        });
        assertNull(EInvoiceApp.dialog);
    }

    @Test
    public void sendRejectsInvalidDraft() throws Exception {
        ui("new");
        edt(() -> {
            click(page(), t("send"));
            assertTrue(docs().isEmpty());
            assertNotNull(EInvoiceApp.toastCard);
        });
    }

    @Test
    public void sendRollsBackWhenSavingFails() throws Exception {
        ui("dash");
        Map<String, Object> d = goodDraft();
        edt(() -> EInvoiceApp.saveTimer.stop());
        Files.createDirectories(EInvoiceApp.DIR.resolve("state.json.tmp"));
        edt(EInvoiceApp::send);
        assertTrue(docs().isEmpty());
        assertSame(d, EInvoiceApp.S.get("draft"));
        bd("1", EInvoiceApp.num(EInvoiceApp.S.get("seq")));
    }

    /** Would open a real mail client; enable with -Deinvoice.test.mail=true. */
    @Test
    public void sendArchivesInvoice() throws Exception {
        ui("dash");
        boolean opensMail = Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.MAIL);
        Assume.assumeTrue(!opensMail || Boolean.getBoolean("einvoice.test.mail"));
        goodDraft().put("number", "RE/1");
        File out = HOME.resolve("sent.xml").toFile();
        Files.deleteIfExists(out.toPath());
        withDialogs(EInvoiceApp::send, choose(out));
        Map<String, Object> doc = docs().get(0);
        assertEquals("RE_1.xml", doc.get("fileName"));
        assertEquals("2034-12-31", doc.get("retainUntil"));
        assertEquals(doc.get("hash"), EInvoiceApp.sha256(Files.readAllBytes(out.toPath())));
        assertNull(EInvoiceApp.S.get("draft"));
        bd("2", EInvoiceApp.num(EInvoiceApp.S.get("seq")));
        assertEquals("docs", EInvoiceApp.S.get("view"));
    }

    @Test
    public void saveFileDialog() throws Exception {
        ui("dash");
        Path f = HOME.resolve("out.txt");
        Files.deleteIfExists(f);
        boolean[] r = new boolean[1];
        withDialogs(() -> r[0] = EInvoiceApp.saveFile("a", utf8("1")), cancelChooser());
        assertFalse(r[0]);
        withDialogs(() -> r[0] = EInvoiceApp.saveFile("a", utf8("1")), choose(f.toFile()));
        assertTrue(r[0]);
        withDialogs(() -> r[0] = EInvoiceApp.saveFile("a", utf8("2")), choose(f.toFile()), answer(JOptionPane.NO_OPTION));
        assertFalse(r[0]);
        assertEquals("1", Files.readString(f));
        withDialogs(() -> r[0] = EInvoiceApp.saveFile("a", utf8("2")), choose(f.toFile()), answer(JOptionPane.YES_OPTION));
        assertTrue(r[0]);
        assertEquals("2", Files.readString(f));
        withDialogs(() -> r[0] = EInvoiceApp.saveFile("a", utf8("2")), choose(HOME.resolve("missing/x").toFile()));
        assertFalse(r[0]);
    }

    @Test
    public void documentsTabsAndDialog() throws Exception {
        ui("dash");
        Map<String, Object> doc = archivedDoc("out");
        ui("docs");
        edt(() -> {
            click(page(), t("tab_in") + " (0)");
            assertTrue(texts(page()).contains(t("none")));
            click(page(), t("tab_out") + " (1)");
            assertEquals("out", EInvoiceApp.S.get("docTab"));
        });
        Path out = HOME.resolve("download.xml");
        Files.deleteIfExists(out);
        Component[] item = new Component[1];
        edt(() -> item[0] = all(page(), EInvoiceApp.Card.class).stream()
            .filter(c -> c.getMouseListeners().length > 0).findFirst().orElseThrow());
        withDialogs(() -> mouseClick(item[0]), d -> {
            assertTrue(texts(d).contains((String) doc.get("hash")));
            click(d, t("m_verify"));
            assertTrue(texts(EInvoiceApp.toastCard).contains(t("verify_ok")));
            click(d, t("m_dl"));
            click(d, t("m_close"));
        }, choose(out.toFile()));
        assertEquals(doc.get("xml"), Files.readString(out));
    }

    @Test
    public void detectsModifiedDocument() throws Exception {
        ui("docs");
        Map<String, Object> doc = archivedDoc("in");
        doc.put("orig", "AAAA");
        doc.put("xml", "broken");
        doc.put("storedAt", "raw");
        withDialogs(() -> EInvoiceApp.openDoc(doc), d -> {
            assertTrue(texts(d).contains(t("err_xml")));
            click(d, t("m_verify"));
            assertTrue(texts(EInvoiceApp.toastCard).contains(t("verify_fail")));
            doc.put("orig", "***");
            click(d, t("m_verify"));
            click(d, t("m_dl"));
            assertTrue(texts(EInvoiceApp.toastCard).contains(t("verify_fail")));
            click(d, t("m_close"));
        });
    }

    @Test
    public void importsSampleAndArchives() throws Exception {
        ui("inbox");
        edt(() -> {
            company().put("phone", "");
            click(page(), t("sample"));
            EInvoiceApp.Inv p = EInvoiceApp.pending.parsed();
            assertEquals("389", p.type);
            assertTrue(EInvoiceApp.checkParsed(p).stream().allMatch(EInvoiceApp.Check::ok));
            click(page(), t("arch_btn"));
            assertNull(EInvoiceApp.pending);
            assertEquals("Molkerei Elbtal eG", docs().get(0).get("partner"));
            assertEquals("in", EInvoiceApp.S.get("docTab"));
            EInvoiceApp.loadSample();
            EInvoiceApp.archivePending(); // duplicate
            assertEquals(1, docs().size());
            assertNotNull(EInvoiceApp.pending);
        });
        withDialogs(() -> click(page(), "XML"), d -> click(d, t("m_close")));
    }

    @Test
    public void archiveRollsBackWhenSavingFails() throws Exception {
        ui("inbox");
        edt(() -> {
            EInvoiceApp.loadSample();
            EInvoiceApp.saveTimer.stop();
            Files.createDirectories(EInvoiceApp.DIR.resolve("state.json.tmp"));
            EInvoiceApp.archivePending();
            assertTrue(docs().isEmpty());
            assertNotNull(EInvoiceApp.pending);
        });
    }

    void importFails(File f, String key) throws Exception {
        edt(() -> {
            EInvoiceApp.hideToast();
            EInvoiceApp.handleFile(f);
        });
        waitFor(() -> EInvoiceApp.toastCard != null);
        edt(() -> assertTrue(texts(EInvoiceApp.toastCard).contains(t(key))));
        assertNull(EInvoiceApp.pending);
    }

    @Test
    public void importsFiles() throws Exception {
        ui("inbox");
        Path f = HOME.resolve("in.xml");
        Files.writeString(f, "no xml");
        importFails(f.toFile(), "err_xml");
        importFails(HOME.resolve("missing.xml").toFile(), "err_file");
        Path pdf = HOME.resolve("plain.pdf");
        Files.write(pdf, pdf("<<>>", utf8("x")));
        importFails(pdf.toFile(), "err_noxml");
        Files.writeString(f, ubl(true));
        edt(() -> EInvoiceApp.handleFile(f.toFile()));
        waitFor(() -> EInvoiceApp.pending != null);
        assertEquals("U-1", EInvoiceApp.pending.parsed().number);
    }

    static Transferable files(Object data) {
        return new Transferable() {
            @Override public DataFlavor[] getTransferDataFlavors() {
                return new DataFlavor[] {DataFlavor.javaFileListFlavor};
            }

            @Override public boolean isDataFlavorSupported(DataFlavor x) {
                return DataFlavor.javaFileListFlavor.equals(x);
            }

            @Override public Object getTransferData(DataFlavor x) throws IOException {
                if (data == null) {
                    throw new IOException("no data");
                }
                return data;
            }
        };
    }

    @Test
    public void dropZone() throws Exception {
        ui("inbox");
        Path f = HOME.resolve("drop.xml");
        Files.writeString(f, ubl(false));
        EInvoiceApp.Card[] drop = new EInvoiceApp.Card[1];
        edt(() -> {
            drop[0] = all(page(), EInvoiceApp.Card.class).stream().filter(c -> c.getTransferHandler() != null).findFirst().orElseThrow();
            TransferHandler h = drop[0].getTransferHandler();
            assertTrue(h.canImport(new TransferHandler.TransferSupport(drop[0], files(List.of()))));
            assertFalse(h.importData(new TransferHandler.TransferSupport(drop[0], files(List.of()))));
            assertFalse(h.importData(new TransferHandler.TransferSupport(drop[0], files(null))));
            assertTrue(h.importData(new TransferHandler.TransferSupport(drop[0], files(List.of(f.toFile())))));
        });
        waitFor(() -> EInvoiceApp.pending != null);
        edt(() -> EInvoiceApp.pending = null);
        withDialogs(() -> mouseClick(drop[0]), choose(f.toFile()));
        waitFor(() -> EInvoiceApp.pending != null);
    }

    @Test
    public void editsCompany() throws Exception {
        ui("settings");
        edt(() -> {
            assertTrue(EInvoiceApp.companyStatus().startsWith("✓"));
            fieldWith("DE123456789").setText("DE1");
            assertEquals("DE1", company().get("vatId"));
            assertTrue(texts(page()).contains(EInvoiceApp.companyStatus()));
            assertTrue(EInvoiceApp.companyStatus().startsWith("✕"));
        });
    }

    @Test
    public void managesPartners() throws Exception {
        ui("settings");
        edt(() -> {
            click(page(), "+ " + t("p_new"));
            click(page(), t("save"));
            assertEquals("new", EInvoiceApp.editId); // name is required
            EInvoiceApp.editMap.put("name", "Neu GmbH");
            goodDraft().put("partnerId", "?");
            click(page(), t("save"));
            assertEquals(3, contacts().size());
            assertEquals(contacts().get(2).get("id"), EInvoiceApp.draft().get("partnerId"));
            click(page(), t("edit"));
            fieldWith("Molkerei Elbtal eG").setText("Umbenannt");
            click(page(), t("save"));
            assertEquals("Umbenannt", contacts().get(0).get("name"));
            assertEquals(3, contacts().size());
            click(page(), t("edit"));
            click(page(), t("cancel"));
            assertNull(EInvoiceApp.editId);
        });
        withDialogs(() -> click(page(), t("del")), answer(JOptionPane.NO_OPTION));
        assertEquals(3, contacts().size());
        edt(() -> click(page(), t("edit")));
        withDialogs(() -> click(page(), t("del")), answer(JOptionPane.YES_OPTION));
        assertEquals(2, contacts().size());
        assertNull(EInvoiceApp.editId);
    }

    @Test
    public void backupExportImportReset() throws Exception {
        ui("settings");
        File f = HOME.resolve("backup.json").toFile();
        Files.deleteIfExists(f.toPath());
        company().put("name", "Backup GmbH");
        withDialogs(() -> click(page(), t("export")), choose(f));
        withDialogs(() -> click(page(), t("reset")), answer(JOptionPane.NO_OPTION));
        assertEquals("Backup GmbH", company().get("name"));
        withDialogs(() -> click(page(), t("reset")), answer(JOptionPane.YES_OPTION));
        assertEquals("Hofgut Lindenau GbR", company().get("name"));
        assertEquals("dash", EInvoiceApp.S.get("view")); // reset returns to the dashboard
        ui("settings");
        withDialogs(() -> click(page(), t("import")), cancelChooser());
        withDialogs(() -> click(page(), t("import")), choose(f), answer(JOptionPane.NO_OPTION));
        assertEquals("Hofgut Lindenau GbR", company().get("name"));
        withDialogs(() -> click(page(), t("import")), choose(f), answer(JOptionPane.YES_OPTION));
        assertEquals("Backup GmbH", company().get("name"));
        Files.writeString(f.toPath(), "{\"a\":1}");
        withDialogs(() -> click(page(), t("import")), choose(f));
        edt(() -> assertTrue(texts(EInvoiceApp.toastCard).contains(t("err_backup"))));
        withDialogs(() -> click(page(), t("import")), choose(HOME.resolve("missing.json").toFile()));
        edt(() -> assertTrue(texts(EInvoiceApp.toastCard).contains(t("err_file"))));
    }

    @Test
    public void toastIsReplacedAndHidden() throws Exception {
        ui("dash");
        edt(() -> {
            EInvoiceApp.toast("one", "");
            Component first = EInvoiceApp.toastCard;
            EInvoiceApp.toast("two", "ok");
            assertNull(first.getParent());
            assertTrue(texts(EInvoiceApp.toastCard).contains("two"));
        });
        waitFor(() -> EInvoiceApp.toastCard == null);
    }

    @Test
    public void closingSavesPendingChanges() throws Exception {
        ui("dash");
        edt(() -> {
            EInvoiceApp.saveSoon();
            EInvoiceApp.saveTimer.stop();
            // Call listeners directly: a real closing event would end the test JVM.
            WindowEvent e = new WindowEvent(EInvoiceApp.frame, WindowEvent.WINDOW_CLOSING);
            for (WindowListener l : EInvoiceApp.frame.getWindowListeners()) {
                l.windowClosing(e);
            }
            assertFalse(EInvoiceApp.dirty);
            assertTrue(Files.exists(EInvoiceApp.FILE));
        });
    }
}
