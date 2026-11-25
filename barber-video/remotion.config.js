// Configuração do Remotion (o "editor de vídeo em código").
import { Config } from "@remotion/cli/config";

Config.setVideoImageFormat("jpeg");
Config.setJpegQuality(92);
Config.setCodec("h264");
Config.setCrf(25);            // boa qualidade e arquivo abaixo de 16 MB (limite do WhatsApp)
Config.setPixelFormat("yuv420p");
Config.setAudioCodec("aac");
Config.setConcurrency(4);
// Usa o Chrome que já está instalado no PC (não precisa baixar outro navegador)
Config.setChromeMode("chrome-for-testing"); // usa o modo "headless novo" do Chrome
Config.setBrowserExecutable("C:/Program Files/Google/Chrome/Application/chrome.exe");
