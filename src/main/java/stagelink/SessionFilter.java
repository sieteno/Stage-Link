package stagelink;

import java.io.IOException;
import java.util.Set;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

@WebFilter(urlPatterns = {"*.jsp", "/portfolio-action", "/material", "/avatar", "/ticket-download", "/ticket-qr"})
public class SessionFilter implements Filter {
    private static final Set<String> ACCOUNT_PAGES = Set.of(
            "/dashboard.jsp", "/profile.jsp", "/portfolio.jsp", "/notifications.jsp", "/reset-password.jsp",
            "/procesarPostulacion.jsp", "/actor-state.jsp", "/saved-audition.jsp", "/portfolio-action", "/material", "/avatar");
    private static final Set<String> PRODUCER_PAGES = Set.of(
            "/create-audition.jsp", "/edit-audition.jsp", "/subscription.jsp", "/actualizarPostulacion.jsp",
            "/producer-state.jsp", "/account-state.jsp", "/my-shows.jsp", "/edit-show.jsp", "/show-action.jsp",
            "/show-sales.jsp", "/check-ticket.jsp");

    @Override
    public void doFilter(ServletRequest rawRequest, ServletResponse rawResponse, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) rawRequest;
        HttpServletResponse response = (HttpServletResponse) rawResponse;
        request.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        HttpSession session = request.getSession();
        if (Web.guest(session)) session.setAttribute("userRole","guest");
        boolean post = "POST".equals(request.getMethod());
        String path = request.getServletPath();
        if (Web.userId(session) == 0 && (ACCOUNT_PAGES.contains(path) || PRODUCER_PAGES.contains(path))) {
            if (post) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            } else {
                response.sendRedirect(request.getContextPath() + "/auth.jsp");
            }
            return;
        }
        if (PRODUCER_PAGES.contains(path) && !Web.producer(session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (Web.producer(session) && Set.of("/portfolio.jsp", "/portfolio-action").contains(path)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String supplied = null;
        try {
            if (post) supplied = request.getParameter("csrf");
        } catch (IllegalStateException tooLarge) {
            response.sendError(413, "El archivo supera el tamaño permitido.");
            return;
        }
        if (post && !Web.validCsrf(session, supplied)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Vuelve a abrir el formulario antes de enviarlo.");
            return;
        }
        chain.doFilter(request, response);
    }
}
