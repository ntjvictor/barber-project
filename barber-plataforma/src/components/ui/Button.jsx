import styles from "./Button.module.css";

/**
 * Botão padrão do sistema.
 * variant: "primary" (preto cheio) | "outline" (contorno) | "ghost" (só texto)
 * size: "md" | "lg"
 * Passe `as={Link}` para usar como link do react-router.
 */
export default function Button({
  as: Component = "button",
  variant = "primary",
  size = "md",
  full = false,
  className = "",
  children,
  ...props
}) {
  const cls = [
    styles.button,
    styles[variant],
    styles[size],
    full ? styles.full : "",
    className,
  ].join(" ");

  return (
    <Component className={cls} {...props}>
      {children}
    </Component>
  );
}
