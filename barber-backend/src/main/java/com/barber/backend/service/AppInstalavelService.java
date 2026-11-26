package com.barber.backend.service;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.PaletaCores;
import com.barber.backend.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O site da barbearia como app instalável no celular (PWA). Só para o plano Mensal + App.
 *
 * O celular exige um "cartão do app" (manifest) e ícones. Os dois são gerados aqui para cada
 * barbearia, com o nome, a logo e a cor da paleta dela. Barbearia sem o plano recebe 404:
 * sem o cartão, o celular nem oferece instalar.
 */
@Service
public class AppInstalavelService {

    private static final Logger log = LoggerFactory.getLogger(AppInstalavelService.class);

    /** Tamanhos de ícone que o Android/Chrome (192, 512) e o iPhone (180) usam. */
    public static final Set<Integer> TAMANHOS = Set.of(180, 192, 512);

    private final BarbeariaService barbeariaService;
    private final UploadService uploadService;

    public AppInstalavelService(BarbeariaService barbeariaService, UploadService uploadService) {
        this.barbeariaService = barbeariaService;
        this.uploadService = uploadService;
    }

    /** Barbearia ativa e com o app liberado; senão 404 (para quem não tem o plano, o app "não existe"). */
    public Barbearia comAppLiberado(String slug) {
        Barbearia b = barbeariaService.buscarAtiva(slug);
        if (!b.isAppLiberado()) {
            throw ApiException.naoEncontrado("App não disponível para esta barbearia.");
        }
        return b;
    }

    /**
     * Cartão do app. "base" é o endereço onde o site está aberto (ex.: https://bardoze.com ou
     * https://seusite.com/bardoze): o app abre nele. O celular só aceita se for o mesmo site da página.
     */
    public Map<String, Object> manifest(String slug, String base, String urlIcone) {
        Barbearia b = comAppLiberado(slug);
        String inicio = limparBase(base) + "/";
        PaletaCores p = b.getPaleta() == null ? PaletaCores.CLASSICO : b.getPaleta();

        Map<String, Object> m = new LinkedHashMap<>();
        // "id" fica sem a marca (é a identidade do app: não pode mudar). O app abre com ?origem=app,
        // e assim o site sabe que está dentro do app instalado (e não mostra "instalar app").
        m.put("id", inicio);
        m.put("name", b.getNome());
        m.put("short_name", b.getNome().length() > 12 ? b.getNome().substring(0, 12).trim() : b.getNome());
        m.put("description", "Agende seu horário na " + b.getNome() + ".");
        m.put("start_url", inicio + "?origem=app");
        m.put("scope", inicio);
        m.put("display", "standalone");
        m.put("orientation", "portrait");
        m.put("lang", "pt-BR");
        m.put("background_color", p.getCorEscura());
        m.put("theme_color", p.getCorEscura());
        // A versão muda quando muda a paleta ou a logo: o endereço do ícone muda junto,
        // e assim o celular/Chrome percebe que precisa atualizar o ícone do app instalado.
        String versao = versaoIcone(b);
        m.put("icons", List.of(
                icone(urlIcone, 192, "any", versao),
                icone(urlIcone, 512, "any", versao),
                icone(urlIcone, 512, "maskable", versao)));
        return m;
    }

    private static Map<String, String> icone(String urlIcone, int tamanho, String proposito, String versao) {
        return Map.of("src", urlIcone.replace("{tamanho}", String.valueOf(tamanho)) + "?v=" + versao,
                "sizes", tamanho + "x" + tamanho, "type", "image/png", "purpose", proposito);
    }

    /** Muda sempre que o ícone mudaria: paleta + logo. */
    public static String versaoIcone(Barbearia b) {
        String paleta = b.getPaleta() == null ? PaletaCores.CLASSICO.name() : b.getPaleta().name();
        String logo = b.getLogoUrl() == null ? "semlogo" : Integer.toHexString(b.getLogoUrl().hashCode());
        return paleta.toLowerCase() + "-" + logo;
    }

    /** Só aceita um endereço http(s) simples, sem nada estranho. */
    static String limparBase(String base) {
        try {
            URI u = URI.create(base == null ? "" : base.trim());
            if ((!"https".equals(u.getScheme()) && !"http".equals(u.getScheme())) || u.getHost() == null
                    || u.getQuery() != null || u.getFragment() != null || u.getUserInfo() != null) {
                throw new IllegalArgumentException();
            }
            String s = u.toString();
            return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
        } catch (IllegalArgumentException e) {
            throw ApiException.invalido("Endereço do site inválido.");
        }
    }

    /**
     * Ícone quadrado em PNG: a logo no meio, sobre a cor escura da paleta.
     * Sem logo (ou logo em WEBP, que o Java não lê), usa a primeira letra do nome.
     * A logo ocupa 70% do ícone: assim o Android pode recortar em círculo sem cortar a logo.
     */
    public byte[] icone(String slug, int tamanho) {
        if (!TAMANHOS.contains(tamanho)) {
            throw ApiException.naoEncontrado("Tamanho de ícone inválido.");
        }
        Barbearia b = comAppLiberado(slug);
        PaletaCores p = b.getPaleta() == null ? PaletaCores.CLASSICO : b.getPaleta();

        BufferedImage img = new BufferedImage(tamanho, tamanho, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.decode(p.getCorEscura()));
            g.fillRect(0, 0, tamanho, tamanho);

            BufferedImage logo = lerLogo(b);
            if (logo != null) {
                double area = tamanho * 0.70;
                double escala = Math.min(area / logo.getWidth(), area / logo.getHeight());
                int w = (int) Math.round(logo.getWidth() * escala);
                int h = (int) Math.round(logo.getHeight() * escala);
                g.drawImage(logo, (tamanho - w) / 2, (tamanho - h) / 2, w, h, null);
            } else {
                String letra = b.getNome().trim().isEmpty() ? "B" : b.getNome().trim().substring(0, 1).toUpperCase();
                g.setColor(Color.decode(p.getCorClara()));
                g.setFont(new Font(Font.SERIF, Font.PLAIN, (int) (tamanho * 0.5)));
                FontMetrics fm = g.getFontMetrics();
                int x = (tamanho - fm.stringWidth(letra)) / 2;
                int y = (tamanho - fm.getHeight()) / 2 + fm.getAscent();
                g.drawString(letra, x, y);
            }
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível gerar o ícone", e);
        }
    }

    private BufferedImage lerLogo(Barbearia b) {
        String url = b.getLogoUrl();
        if (url == null || !url.startsWith("/uploads/")) return null;
        Path arquivo = uploadService.getPasta().resolve(url.substring("/uploads/".length())).normalize();
        if (!arquivo.startsWith(uploadService.getPasta()) || !Files.isRegularFile(arquivo)) return null;
        try {
            return ImageIO.read(arquivo.toFile()); // null se for WEBP (o Java não lê)
        } catch (IOException e) {
            log.warn("Não foi possível ler a logo {}: {}", arquivo, e.getMessage());
            return null;
        }
    }
}
