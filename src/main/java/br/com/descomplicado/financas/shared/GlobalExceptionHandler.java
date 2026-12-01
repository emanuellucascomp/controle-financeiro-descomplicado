package br.com.descomplicado.financas.shared;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@ControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
  @ResponseStatus(HttpStatus.NOT_FOUND)
  String notFound(Model model) {
    model.addAttribute("errorTitle", "Página não encontrada");
    model.addAttribute("errorMessage", "Confira o endereço ou volte ao dashboard para continuar.");
    return "error/generic";
  }

  @ExceptionHandler(BusinessException.class)
  @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
  String business(BusinessException exception, Model model) {
    model.addAttribute("errorTitle", "Confira esta operação");
    model.addAttribute("errorMessage", exception.getMessage());
    return "error/generic";
  }

  @ExceptionHandler({
    org.springframework.dao.DataIntegrityViolationException.class,
    org.springframework.orm.ObjectOptimisticLockingFailureException.class
  })
  @ResponseStatus(HttpStatus.CONFLICT)
  String conflict(Model model) {
    model.addAttribute("errorTitle", "A operação não foi concluída");
    model.addAttribute(
        "errorMessage",
        "O cadastro já existe, foi alterado em outra janela ou possui vínculos. Reabra a página e"
            + " confira os dados.");
    return "error/generic";
  }

  @ExceptionHandler({
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
    org.springframework.web.bind.MissingServletRequestParameterException.class
  })
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  String invalidParameter(Model model) {
    return invalidInput(model);
  }

  @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
  @ResponseStatus(HttpStatus.METHOD_NOT_ALLOWED)
  String methodNotAllowed(Model model) {
    model.addAttribute("errorTitle", "Método não permitido");
    model.addAttribute("errorMessage", "Use o formulário da página para realizar esta operação.");
    return "error/generic";
  }

  @ExceptionHandler(IllegalArgumentException.class)
  @ResponseStatus(HttpStatus.BAD_REQUEST)
  String invalidInput(Model model) {
    model.addAttribute("errorTitle", "Não foi possível concluir a operação");
    model.addAttribute("errorMessage", "Confira os dados informados e tente novamente.");
    return "error/generic";
  }

  @ExceptionHandler(Exception.class)
  @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
  String unexpected(Exception exception, Model model) {
    String reference = UUID.randomUUID().toString();
    LOG.error(
        "Falha interna. Referência: {}; tipo: {}", reference, exception.getClass().getSimpleName());
    model.addAttribute("errorTitle", "Ocorreu um imprevisto");
    model.addAttribute(
        "errorMessage",
        "Tente novamente. Se persistir, consulte os logs com a referência " + reference);
    return "error/generic";
  }
}
