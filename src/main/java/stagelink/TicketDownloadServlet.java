package stagelink;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/ticket-download")
public class TicketDownloadServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try (Connection conn=Database.open()) {
            Ticketing.Receipt receipt=Ticketing.find(conn,TicketSession.viewer(request.getSession()),Web.field(request,"code"));
            if (receipt==null) { response.sendError(404,"No se encontró el comprobante de tu compra."); return; }
            byte[] pdf=TicketPdf.create(receipt);
            response.setContentType("application/pdf");
            response.setHeader("X-Content-Type-Options","nosniff");
            response.setHeader("Content-Disposition","attachment; filename=\"entradas-"+receipt.code()+".pdf\"");
            response.setContentLength(pdf.length);
            response.getOutputStream().write(pdf);
        } catch (SQLException error) {
            log("No se pudo descargar la entrada.",error); response.sendError(503,"No se pudo recuperar el comprobante. Intenta de nuevo.");
        }
    }
}
