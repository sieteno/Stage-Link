package stagelink;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

public final class TicketPdf {
    private TicketPdf() {}
    private static BitMatrix qr(String value) throws IOException {
        try { return new QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,33,33,Map.of(EncodeHintType.MARGIN,1)); }
        catch (WriterException error) { throw new IOException("No se pudo generar el código de entrada.",error); }
    }
    public static String qrSvg(String value) throws IOException {
        BitMatrix matrix=qr(value);
        StringBuilder path=new StringBuilder();
        for (int y=0;y<matrix.getHeight();y++) for (int x=0;x<matrix.getWidth();x++) {
            if (matrix.get(x,y)) path.append("M").append(x).append(" ").append(y).append("h1v1h-1z");
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 "+matrix.getWidth()+" "+matrix.getHeight()+"\">"
                + "<rect width=\"100%\" height=\"100%\" fill=\"white\"/><path d=\""+path+"\" fill=\"black\"/></svg>";
    }
    private static String printable(PDFont font, String value) throws IOException {
        StringBuilder result=new StringBuilder();
        for (int code : (value==null?"":value).replaceAll("[\\p{Cntrl}]"," ").codePoints().toArray()) {
            String character=new String(Character.toChars(code));
            try { font.encode(character); result.append(character); }
            catch (IllegalArgumentException error) { result.append('?'); }
        }
        return result.toString();
    }
    private static void text(PDPageContentStream canvas, PDFont font, float size, float x, float y, String value) throws IOException {
        canvas.beginText(); canvas.setFont(font,size); canvas.newLineAtOffset(x,y); canvas.showText(printable(font,value)); canvas.endText();
    }
    private static List<String> wrap(PDFont font, float size, float width, String value) throws IOException {
        List<String> lines=new ArrayList<>();
        StringBuilder line=new StringBuilder();
        for (int code : printable(font,value).codePoints().toArray()) {
            String c=new String(Character.toChars(code));
            if (font.getStringWidth(line+c)/1000*size>width && !line.isEmpty()) {
                lines.add(line.toString().strip()); line.setLength(0);
            }
            line.append(c);
        }
        if (!line.isEmpty()) lines.add(line.toString().strip());
        return lines;
    }
    public static byte[] create(Ticketing.Receipt receipt) throws IOException {
        try (PDDocument document=new PDDocument(); ByteArrayOutputStream result=new ByteArrayOutputStream()) {
            PDFont regular=new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            for (Ticketing.Entry entry : receipt.entries()) {
                PDPage page=new PDPage(PDRectangle.A4); document.addPage(page);
                try (PDPageContentStream canvas=new PDPageContentStream(document,page)) {
                    float width=page.getMediaBox().getWidth();
                    canvas.setNonStrokingColor(Color.BLACK); canvas.addRect(0,757,width,85); canvas.fill();
                    canvas.setNonStrokingColor(Color.WHITE); text(canvas,bold,24,40,794,"StageLink");
                    text(canvas,bold,11,377,796,"ENTRADA DE PRUEBA");
                    canvas.setNonStrokingColor(Color.BLACK);
                    float titleSize=receipt.title().length()>80?16:22;
                    float y=727;
                    for (String line : wrap(bold,titleSize,515,receipt.title())) { text(canvas,bold,titleSize,40,y,line); y-=titleSize+4; }
                    y-=12;
                    text(canvas,bold,11,40,y,Shows.date(receipt.startsAt())+" · Hora de Panamá"); y-=26;
                    for (String line : wrap(regular,11,515,receipt.venue())) { text(canvas,regular,11,40,y,line); y-=14; }
                    y-=10;
                    for (String line : wrap(regular,10,515,receipt.address())) { text(canvas,regular,10,40,y,line); y-=12; }
                    y-=14;
                    for (String line : wrap(bold,11,515,"Zona: "+entry.zoneName())) { text(canvas,bold,11,40,y,line); y-=14; }
                    text(canvas,regular,10,40,y-3,"Acceso general · Entrada n.º "+entry.number()); y-=27;
                    for (String line : wrap(regular,10,515,"A nombre de: "+receipt.buyerName())) { text(canvas,regular,10,40,y,line); y-=12; }
                    y-=16;
                    text(canvas,bold,12,40,y,"Precio de prueba: "+Shows.money(entry.priceCents()));
                    canvas.setStrokingColor(new Color(200,200,195)); canvas.moveTo(40,220); canvas.lineTo(555,220); canvas.stroke();
                    text(canvas,bold,11,40,188,"CÓDIGO DE ENTRADA");
                    text(canvas,regular,10,40,167,entry.code());
                    text(canvas,regular,10,40,132,"Cada código permite un solo acceso.");
                    if ("used".equals(entry.state())) {
                        canvas.setNonStrokingColor(new Color(138,79,0));
                        text(canvas,bold,11,40,106,"ESTADO: YA UTILIZADA");
                        canvas.setNonStrokingColor(Color.BLACK);
                    }
                    BitMatrix matrix=qr(entry.code());
                    float cell=140f/matrix.getWidth();
                    for (int row=0;row<matrix.getHeight();row++) for (int col=0;col<matrix.getWidth();col++) {
                        if (matrix.get(col,row)) canvas.addRect(415+col*cell,70+(matrix.getHeight()-row-1)*cell,cell,cell);
                    }
                    canvas.fill();
                    text(canvas,regular,9,40,53,"Compra: "+receipt.code());
                    text(canvas,regular,8,40,30,"Demostración académica. Sin cobro real. Conserva esta entrada y su código.");
                }
            }
            document.getDocumentInformation().setTitle("Entradas "+receipt.code());
            document.getDocumentInformation().setAuthor("StageLink");
            document.save(result);
            return result.toByteArray();
        }
    }
}
