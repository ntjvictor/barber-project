import styles from "./style.module.css";
import { Link } from "react-router-dom";

import barberHome from "../../assets/barberhome2.png";
import whatsapp from "../../assets/whatsapp-logo.png";
import instagram from "../../assets/instagram-logo.png";
import email from "../../assets/email-logo.png";
import phone from "../../assets/tell-logo.png";

function Home() {
  return (
    <>
      <header>
        <a href="#" className={styles.titleheader}>
          BARBER CLUBE
        </a>

        <nav id="buttonlogin">
          <Link className={styles.buttonlogin} to="/login">
            LOGIN
          </Link>
        </nav>

        <div className={styles["menu-icon"]} id="menuIcon">
          &#9776;
        </div>
      </header>

      <main>
        <div className={styles.bannerhome}>
          <div className={styles.barberhome}>
            <img src={barberHome} alt="Barbeiro" />
          </div>

          <div className={styles.contatohome}>
            <a href="#" target="_blank" rel="noreferrer" title="WhatsApp">
              <img src={whatsapp} alt="WhatsApp" />
            </a>

            <a href="#" target="_blank" rel="noreferrer" title="Instagram">
              <img src={instagram} alt="Instagram" />
            </a>

            <a href="#" target="_blank" rel="noreferrer" title="Email">
              <img src={email} alt="Email" />
            </a>

            <a href="#" target="_blank" rel="noreferrer" title="Telefone">
              <img src={phone} alt="Telefone" />
            </a>
          </div>

          <section className={styles.textbanner}>
            <h1>ATENDIMENTO DE EXCELÊNCIA</h1>

            <h2>
              CUIDAMOS DO SEU{" "}
              <span className={styles.decorationbannertext}>
                CABELO
              </span>{" "}
              E{" "}
              <span className={styles.decorationbannertext}>
                VISUAL
              </span>
            </h2>

            <p>
              Barber Clube é uma barbearia moderna e acolhedora localizada em
              Belo Horizonte, Minas Gerais, dedicada a oferecer serviços de
              alta qualidade para o cuidado masculino. Fundada em 01 de janeiro
              de 2025, a Barber Clube nasceu do sonho do nosso dono, Victor, de
              criar um espaço onde estilo, conforto e atendimento personalizado
              se unem para proporcionar a melhor experiência para nossos
              clientes.
            </p>
          </section>

          <a href="#" className={styles.bottonagendar}>
            AGENDAR HORÁRIO
          </a>
        </div>
      </main>
    </>
  );
}

export default Home;