package com.khata.web;

import com.khata.domain.EntryType;
import com.khata.dto.HistoryRow;
import com.khata.dto.Statement;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.GlyphLayoutFontManager.FontLoadException;
import org.openpdf.text.pdf.GlyphLayoutManager;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Draws a statement as a PDF.
 *
 * Nepali names need two things: a font that has the letters (Mukta, the font of the website), and
 * the GlyphLayoutManager, which joins the letters. Without it श्री would be printed as श ् र ी.
 */
@Component
public class StatementPdf {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final Color MAROON = new Color(0x8c1d35);
    private static final Color LINE = new Color(0xe4dde0);

    private final Money money;
    private final GlyphLayoutManager letters = new GlyphLayoutManager().setWriteActualText(true);
    private final Font normal;
    private final Font bold;
    private final Font title;
    private final Font tableHead;

    /** The fonts are read once, when the app starts. */
    public StatementPdf(Money money) throws IOException, FontLoadException {
        this.money = money;
        this.normal = load("Mukta-Regular.ttf");
        this.bold = load("Mukta-Bold.ttf");
        this.title = new Font(bold.getBaseFont(), 20, Font.NORMAL, MAROON);
        this.tableHead = new Font(bold.getBaseFont(), 10, Font.NORMAL, Color.WHITE);
    }

    private Font load(String file) throws IOException, FontLoadException {
        try (InputStream in = new ClassPathResource("fonts/" + file).getInputStream()) {
            return letters.loadFont(file, in, 10);
        }
    }

    /** One PDF at a time ("synchronized"), because all of them share the loaded fonts. */
    public synchronized byte[] draw(String shopName, Statement statement) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4).setGlyphLayoutManager(letters);
        PdfWriter.getInstance(document, out);
        document.open();
        document.add(new Paragraph(shopName, title));
        document.add(new Paragraph("Statement for " + statement.customerName(), bold));
        document.add(new Paragraph(date(statement.from()) + " to " + date(statement.to()), normal));
        document.add(table(statement));
        document.close();
        return out.toByteArray();
    }

    private PdfPTable table(Statement statement) {
        PdfPTable table = new PdfPTable(new float[]{16, 30, 17, 17, 20}); // column widths in percent
        table.setWidthPercentage(100);
        table.setSpacingBefore(14);

        for (String heading : new String[]{"Date", "Details", "Udhaar", "Payment", "Balance"}) {
            PdfPCell cell = cell(heading, tableHead, !heading.equals("Date") && !heading.equals("Details"));
            cell.setBackgroundColor(MAROON);
            table.addCell(cell);
        }
        table.setHeaderRows(1); // repeated at the top of every page

        balanceRow(table, statement.from(), "Opening balance", money.describeBalance(statement.opening()));
        for (HistoryRow row : statement.rows()) {
            boolean credit = row.type() == EntryType.CREDIT;
            String amount = money.format(row.amount());
            table.addCell(cell(date(row.date()), normal, false));
            table.addCell(cell(row.note() == null ? row.label() : row.label() + "\n" + row.note(), normal, false));
            table.addCell(cell(credit ? amount : "", normal, true));
            table.addCell(cell(credit ? "" : amount, normal, true));
            table.addCell(cell(money.describeBalance(row.balance()), normal, true));
        }
        balanceRow(table, statement.to(), "Closing balance", money.describeBalance(statement.closing()));
        return table;
    }

    private void balanceRow(PdfPTable table, LocalDate date, String label, String balance) {
        table.addCell(cell(date(date), bold, false));
        PdfPCell text = cell(label, bold, false);
        text.setColspan(3);
        table.addCell(text);
        table.addCell(cell(balance, bold, true));
    }

    private PdfPCell cell(String text, Font font, boolean amount) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setLeading(15, 0); // line height: Nepali letters are tall and need the space
        cell.setHorizontalAlignment(amount ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        cell.setBorder(PdfPCell.BOTTOM);
        cell.setBorderColor(LINE);
        cell.setPadding(5);
        return cell;
    }

    private static String date(LocalDate date) {
        return DATE.format(date);
    }
}
