package app.habitforge.config;

import app.habitforge.habit.NotFoundException;
import app.habitforge.user.StaleSessionException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

@ControllerAdvice
class ErrorAdvice {

    @ExceptionHandler(StaleSessionException.class)
    String staleSession(HttpServletRequest request) throws ServletException {
        request.logout();
        return "redirect:/login";
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String notFound() {
        return "error";
    }
}
