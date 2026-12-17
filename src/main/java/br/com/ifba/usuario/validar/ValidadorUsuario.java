/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package br.com.ifba.usuario.validar;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 *
 * @author henrymf
 */
public class ValidadorUsuario {
    private static final List<String> PALAVRAS_PROIBIDAS = List.of(
            ResourceBundle.getBundle("br.com.ifba.usuario.validar.login", Locale.ROOT)
                    .getString("palavrasProibidas").split("\\s*,\\s*"));

    private static final DateTimeFormatter DATA_BR =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    public static boolean camposPreenchidos(String... campos) {
        if (campos == null || campos.length == 0) {
            return false;
        }

        for (String campo : campos) {
            if (campo == null || campo.isBlank()) {
                return false;
            }
        }

        return true;
    }

    public static boolean senhasConferem(String senha, String confirmacaoSenha) {
        return senha != null && senha.equals(confirmacaoSenha);
    }

    public static boolean cpfValido(String cpf) {
        if (cpf == null) {
            return false;
        }

        cpf = cpf.trim();
        if (!cpf.matches("[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2}")) {
            return false;
        }
        String digitos = cpf.replace(".", "").replace("-", "");
        if (digitos.chars().distinct().count() == 1) return false;
        return digitoCpf(digitos, 9) == digitos.charAt(9) - '0'
                && digitoCpf(digitos, 10) == digitos.charAt(10) - '0';
    }

    private static int digitoCpf(String digitos, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += (digitos.charAt(i) - '0') * (quantidade + 1 - i);
        }
        return (soma * 10 % 11) % 10;
    }

    public static boolean nascimentoValido(String nascimento) {
        if (nascimento == null) return false;
        String texto = nascimento.trim();
        if (texto.length() != 10) return false;
        DateTimeFormatter formato = texto.contains("/") ? DATA_BR : DateTimeFormatter.ISO_LOCAL_DATE;
        try {
            LocalDate data = LocalDate.parse(texto, formato);
            return data.getYear() > 0 && !data.isAfter(LocalDate.now());
        } catch (DateTimeParseException erro) {
            return false;
        }
    }

    public static boolean contemPalavraProibida(String login) {
        if (login == null || login.isBlank()) {
            return false;
        }
        String loginEmMinusculas = login.toLowerCase(Locale.ROOT);

        for (String palavraProibida : PALAVRAS_PROIBIDAS) {
            if (loginEmMinusculas.contains(palavraProibida)) {
                return true;
            }
        }
        return false;
    }
}
