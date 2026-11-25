import { Navigate, Outlet, useLocation, useParams } from "react-router-dom";
import { getUsuario, paginaInicial } from "../services/auth";

/**
 * Protege um grupo de rotas no front.
 * - Sem login (ou logado em OUTRA barbearia): manda para o login desta barbearia.
 * - Logado, mas sem o papel certo: manda para a página inicial do papel dele.
 *
 * Uso: <Route element={<RequireAuth papeis={["DONO"]} />}> ... </Route>
 */
export default function RequireAuth({ papeis }) {
  const { slug } = useParams();
  const location = useLocation();
  const usuario = getUsuario();

  if (!usuario || usuario.barbearia?.slug !== slug) {
    return <Navigate to={`/${slug}/login`} replace state={{ voltarPara: location.pathname }} />;
  }

  if (papeis && !papeis.includes(usuario.papel)) {
    return <Navigate to={paginaInicial(usuario)} replace />;
  }

  return <Outlet />;
}
