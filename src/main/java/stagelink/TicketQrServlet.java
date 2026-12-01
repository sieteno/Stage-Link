package stagelink;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@WebServlet("/ticket-qr")
public class TicketQrServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try (Connection conn=Database.open()) {
            Ticketing.Receipt receipt=Ticketing.find(conn,TicketSession.viewer(request.getSession()),Web.field(request,"purchase"));
            String code=Web.field(request,"entry");
            if (receipt==null || receipt.entries().stream().noneMatch(entry -> entry.code().equals(code))) {
                response.sendError(404); return;
            }
            response.setContentType("image/svg+xml; charset=UTF-8");
            response.setHeader("X-Content-Type-Options","nosniff");
            response.setHeader("Content-Security-Policy","default-src 'none'; style-src 'unsafe-inline'");
            response.getWriter().print(TicketPdf.qrSvg(code));
        } catch (SQLException error) { log("No se pudo recuperar el código de entrada.",error); response.sendError(503); }
    }
}
