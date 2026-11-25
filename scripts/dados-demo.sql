-- =====================================================================================
-- DADOS DE DEMONSTRAÇÃO (fictícios) para vídeo de divulgação — barbearia "barberclube".
--
-- Cria ~6 meses de movimento (jun–nov/2026): clientes, atendimentos, planos, vendas e despesas.
-- Os clientes de demonstração têm e-mail @demo.invalid e NÃO conseguem fazer login.
--
-- ANTES de rodar: faça backup (scripts\backup-banco.ps1).
-- DEPOIS do vídeo: volte ao normal restaurando o backup (scripts\restaurar-banco.ps1 <arquivo>).
--
-- Como rodar (PowerShell, na pasta do projeto):
--   docker cp scripts\dados-demo.sql barber-postgres:/tmp/demo.sql
--   docker exec barber-postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -f /tmp/demo.sql'
-- =====================================================================================

DO $$
DECLARE
    bid        bigint;
    hoje       date := date '2026-11-23';
    inicio_dem date := date '2026-06-01';

    nomes      text[] := ARRAY['Lucas','Gabriel','Mateus','Pedro','Rafael','Felipe','Bruno','Thiago','Gustavo','Rodrigo',
                               'Diego','André','Leonardo','Vinícius','Caio','João','Marcelo','Eduardo','Henrique','Daniel',
                               'Arthur','Bernardo','Davi','Enzo','Igor','Renan','Murilo','Otávio','Samuel','Victor',
                               'Fábio','Ricardo','Paulo','Fernando','Alexandre','Wesley','Kaique','Nicolas','Breno','Luan'];
    sobrenomes text[] := ARRAY['Silva','Santos','Oliveira','Souza','Rodrigues','Ferreira','Alves','Pereira','Lima','Gomes',
                               'Costa','Ribeiro','Martins','Carvalho','Almeida','Lopes','Soares','Fernandes','Vieira','Barbosa',
                               'Rocha','Dias','Nascimento','Andrade','Moreira','Nunes','Marques','Machado','Mendes','Freitas'];

    clientes   bigint[] := '{}';
    assinantes bigint[] := '{}';
    barbeiros  bigint[];
    serv_id    bigint[];
    serv_preco numeric[];
    serv_dur   int[];
    serv_nome  text[];
    serv_peso  int[];
    prod_id    bigint[];
    prod_preco numeric[];
    prod_nome  text[];

    s_barba bigint; s_combo bigint; s_degrade bigint; s_sobr bigint; s_corte bigint;
    p_oleo bigint; p_shampoo bigint; p_cera bigint; p_pomada bigint;
    pl_mensal bigint; pl_premium bigint;

    d date; dow int; mes_idx int; qtd int; i int; j int; k int; b bigint; cli bigint;
    cursor_min int[];       -- próximo horário livre (em minutos) de cada barbeiro no dia
    s int; dur int; ini timestamp; fim timestamp;
    st text; forma text; preco numeric; preco_orig numeric; promo text; pago boolean;
    r double precision; nome_cli text; ass_id bigint; inicio_ass date; m date; status_ass text; fim_ass date;
    total_peso int; alvo int; acum int;
BEGIN
    PERFORM setseed(0.42);
    SELECT id INTO bid FROM barbearias WHERE slug = 'barberclube';
    IF bid IS NULL THEN RAISE EXCEPTION 'Barbearia barberclube não encontrada'; END IF;

    -- ---------------- Catálogo (completa o que falta) ----------------
    SELECT id INTO s_corte FROM servicos WHERE barbearia_id = bid AND nome = 'Corte masculino';
    IF s_corte IS NULL THEN
        INSERT INTO servicos (barbearia_id, nome, preco, duracao_minutos, ativo, descricao)
        VALUES (bid, 'Corte masculino', 45, 40, true, 'Corte na tesoura ou máquina, com acabamento.') RETURNING id INTO s_corte;
    END IF;
    INSERT INTO servicos (barbearia_id, nome, preco, duracao_minutos, ativo, descricao)
    VALUES (bid, 'Barba', 35, 30, true, 'Barba com toalha quente e navalha.') RETURNING id INTO s_barba;
    INSERT INTO servicos (barbearia_id, nome, preco, duracao_minutos, ativo, descricao)
    VALUES (bid, 'Corte + Barba', 70, 60, true, 'O combo completo.') RETURNING id INTO s_combo;
    INSERT INTO servicos (barbearia_id, nome, preco, duracao_minutos, ativo, descricao)
    VALUES (bid, 'Degradê', 50, 45, true, 'Fade na navalha, do zero ao topo.') RETURNING id INTO s_degrade;
    INSERT INTO servicos (barbearia_id, nome, preco, duracao_minutos, ativo, descricao)
    VALUES (bid, 'Sobrancelha', 15, 15, true, 'Design na navalha.') RETURNING id INTO s_sobr;

    serv_id    := ARRAY[s_corte, s_barba, s_combo, s_degrade, s_sobr];
    serv_nome  := ARRAY['Corte masculino','Barba','Corte + Barba','Degradê','Sobrancelha'];
    serv_preco := ARRAY[45, 35, 70, 50, 15]::numeric[];
    serv_dur   := ARRAY[40, 30, 60, 45, 15];
    serv_peso  := ARRAY[38, 12, 28, 18, 4];   -- o que mais sai: corte e combo
    UPDATE servicos SET preco = 45 WHERE id = s_corte;

    SELECT id INTO p_pomada FROM produtos WHERE barbearia_id = bid AND nome = 'Pomada modeladora';
    IF p_pomada IS NULL THEN
        INSERT INTO produtos (barbearia_id, nome, preco, ativo, estoque) VALUES (bid, 'Pomada modeladora', 35, true, 40) RETURNING id INTO p_pomada;
    END IF;
    INSERT INTO produtos (barbearia_id, nome, preco, ativo, estoque, descricao) VALUES (bid, 'Óleo para barba', 40, true, 25, 'Hidrata e perfuma.') RETURNING id INTO p_oleo;
    INSERT INTO produtos (barbearia_id, nome, preco, ativo, estoque, descricao) VALUES (bid, 'Shampoo anticaspa', 32, true, 30, NULL) RETURNING id INTO p_shampoo;
    INSERT INTO produtos (barbearia_id, nome, preco, ativo, estoque, descricao) VALUES (bid, 'Cera efeito matte', 30, true, 35, NULL) RETURNING id INTO p_cera;
    prod_id    := ARRAY[p_pomada, p_oleo, p_shampoo, p_cera];
    prod_nome  := ARRAY['Pomada modeladora','Óleo para barba','Shampoo anticaspa','Cera efeito matte'];
    prod_preco := ARRAY[35, 40, 32, 30]::numeric[];

    SELECT id INTO pl_mensal FROM planos WHERE barbearia_id = bid AND nome = 'Mensal';
    IF pl_mensal IS NULL THEN
        INSERT INTO planos (barbearia_id, nome, preco, usos_por_mes, ativo, descricao)
        VALUES (bid, 'Mensal', 120, NULL, true, 'Seu corte garantido todo mês.') RETURNING id INTO pl_mensal;
    END IF;
    INSERT INTO planos (barbearia_id, nome, preco, usos_por_mes, ativo, descricao)
    VALUES (bid, 'Premium', 180, NULL, true, 'Corte e barba ilimitados.') RETURNING id INTO pl_premium;
    -- o plano Premium cobre corte, barba e combo; o Mensal cobre o corte
    BEGIN
        EXECUTE 'INSERT INTO plano_servicos (plano_id, servico_id) VALUES ($1,$2),($1,$3),($1,$4),($1,$5)'
            USING pl_premium, s_corte, s_barba, s_combo, s_degrade;
    EXCEPTION WHEN undefined_table OR undefined_column THEN
        RAISE NOTICE 'Tabela de serviços do plano com outro nome: Premium ficou sem serviços (não afeta os números).';
    END;

    -- ---------------- Equipe que atende ----------------
    SELECT array_agg(id ORDER BY id) INTO barbeiros FROM users
    WHERE barbearia_id = bid AND ativo AND NOT removido
      AND (papel = 'BARBEIRO' OR (papel = 'DONO' AND atende_clientes));
    IF barbeiros IS NULL OR array_length(barbeiros, 1) = 0 THEN RAISE EXCEPTION 'Nenhum barbeiro ativo'; END IF;

    -- ---------------- Clientes (fictícios, sem login) ----------------
    FOR i IN 1..160 LOOP
        nome_cli := nomes[1 + floor(random() * array_length(nomes, 1))::int] || ' ' ||
                    sobrenomes[1 + floor(random() * array_length(sobrenomes, 1))::int];
        INSERT INTO users (barbearia_id, name, email, phone, password, papel, ativo, atende_clientes, removido,
                           tentativas_falhas, criado_em, termos_aceitos_em)
        VALUES (bid, nome_cli, 'cliente' || i || '@demo.invalid',
                '3199' || lpad((floor(random() * 10000000))::text, 7, '0'),
                'demo-sem-login', 'CLIENTE', true, false, false, 0,
                (inicio_dem - 10 + floor(random() * 160)::int)::timestamp + time '10:00',
                (inicio_dem - 10 + floor(random() * 160)::int)::timestamp + time '10:00')
        RETURNING id INTO cli;
        clientes := clientes || cli;
    END LOOP;

    -- ---------------- Planos: ~38 assinantes ----------------
    FOR i IN 1..38 LOOP
        cli := clientes[i * 4];
        inicio_ass := inicio_dem + floor(random() * 165)::int;
        r := random();
        status_ass := CASE WHEN i <= 32 THEN 'ATIVA' WHEN i <= 36 THEN 'CANCELADA' ELSE 'SUSPENSA' END;
        INSERT INTO assinaturas (barbearia_id, cliente_id, plano_id, plano_nome, preco, status, criada_em, valida_ate, cancelada_em)
        VALUES (bid, cli,
                CASE WHEN r < 0.7 THEN pl_mensal ELSE pl_premium END,
                CASE WHEN r < 0.7 THEN 'Mensal' ELSE 'Premium' END,
                CASE WHEN r < 0.7 THEN 120 ELSE 180 END,
                status_ass, inicio_ass::timestamp + time '11:00', NULL,
                CASE WHEN status_ass = 'CANCELADA' THEN (hoje - 20)::timestamp ELSE NULL END)
        RETURNING id INTO ass_id;

        -- mensalidades recebidas: uma por mês desde a assinatura
        fim_ass := CASE status_ass WHEN 'CANCELADA' THEN hoje - 20 WHEN 'SUSPENSA' THEN hoje - 35 ELSE hoje END;
        m := inicio_ass;
        WHILE m <= fim_ass LOOP
            INSERT INTO recebimentos_planos (barbearia_id, assinatura_id, plano_nome, cobranca_id, valor, data)
            SELECT bid, ass_id, a.plano_nome, 'demo_' || ass_id || '_' || to_char(m, 'YYYYMM'), a.preco, m
            FROM assinaturas a WHERE a.id = ass_id;
            UPDATE assinaturas SET valida_ate = (m + interval '1 month' - interval '1 day')::date WHERE id = ass_id;
            m := (m + interval '1 month')::date;
        END LOOP;
        IF status_ass IN ('ATIVA', 'SUSPENSA') THEN assinantes := assinantes || cli; END IF;
    END LOOP;

    total_peso := 0;
    FOR k IN 1..array_length(serv_peso, 1) LOOP total_peso := total_peso + serv_peso[k]; END LOOP;

    -- ---------------- Atendimentos: terça a sábado, 9h às 19h ----------------
    d := inicio_dem;
    WHILE d <= hoje + 6 LOOP
        dow := extract(isodow FROM d);              -- 1=segunda ... 7=domingo
        IF dow BETWEEN 2 AND 6 THEN
            mes_idx := (extract(year FROM d) - 2026) * 12 + extract(month FROM d) - 6;   -- jun=0 ... nov=5
            qtd := 7 + mes_idx * 2 + floor(random() * 5)::int + CASE WHEN dow IN (5, 6) THEN 4 ELSE 0 END;
            IF d > hoje THEN qtd := greatest(4, qtd - 5); END IF;          -- semana que vem: agenda já enchendo
            cursor_min := array_fill(9 * 60, ARRAY[array_length(barbeiros, 1)]);

            FOR i IN 1..qtd LOOP
                k := 1 + floor(random() * array_length(barbeiros, 1))::int;
                -- serviço sorteado pelo peso
                -- (o laço usa outra variável: a variável de um FOR some quando o laço termina)
                alvo := floor(random() * total_peso)::int; acum := 0; s := 1;
                FOR j IN 1..array_length(serv_peso, 1) LOOP
                    acum := acum + serv_peso[j];
                    IF alvo < acum THEN s := j; EXIT; END IF;
                END LOOP;
                dur := serv_dur[s];
                -- encaixa no próximo horário livre do barbeiro (arredondado de 15 em 15 min)
                cursor_min[k] := cursor_min[k] + (floor(random() * 3)::int) * 15;
                IF cursor_min[k] + dur > 19 * 60 THEN CONTINUE; END IF;
                ini := d + make_interval(mins => cursor_min[k]);
                fim := ini + make_interval(mins => dur);
                cursor_min[k] := cursor_min[k] + dur;

                r := random();
                forma := CASE WHEN r < 0.58 THEN 'PAGAR_NA_BARBEARIA' WHEN r < 0.84 THEN 'PAGO_ONLINE' ELSE 'PLANO' END;
                IF forma = 'PLANO' AND (array_length(assinantes, 1) IS NULL OR s NOT IN (1, 2, 3, 4)) THEN
                    forma := 'PAGAR_NA_BARBEARIA';
                END IF;
                IF forma = 'PLANO' THEN
                    cli := assinantes[1 + floor(random() * array_length(assinantes, 1))::int];
                    preco := 0; preco_orig := serv_preco[s]; promo := 'Plano';
                ELSE
                    cli := clientes[1 + floor(random() * array_length(clientes, 1))::int];
                    preco := serv_preco[s]; preco_orig := NULL; promo := NULL;
                END IF;

                IF d > hoje OR (d = hoje AND false) THEN
                    st := 'AGENDADO';
                ELSIF random() < 0.08 THEN
                    st := 'CANCELADO';
                ELSE
                    st := 'CONCLUIDO';
                END IF;
                pago := (st = 'CONCLUIDO') OR forma IN ('PAGO_ONLINE', 'PLANO');
                IF st = 'CANCELADO' THEN pago := false; END IF;

                INSERT INTO agendamentos (barbearia_id, cliente_id, barbeiro_id, servico_id, servico_nome, preco,
                                          preco_original, promocao_nome, inicio, fim, status, forma_pagamento, pago,
                                          pago_em, cancelado_em, criado_em)
                VALUES (bid, cli, barbeiros[k], serv_id[s], serv_nome[s], preco, preco_orig,
                        CASE WHEN promo IS NOT NULL THEN 'Plano' ELSE NULL END,
                        ini, fim, st, forma, pago,
                        CASE WHEN pago THEN (ini - interval '1 day') ELSE NULL END,
                        CASE WHEN st = 'CANCELADO' THEN (ini - interval '5 hours') ELSE NULL END,
                        ini - make_interval(days => 1 + floor(random() * 6)::int));
            END LOOP;

            -- vendas de produtos do dia (só dias que já passaram)
            IF d <= hoje THEN
                FOR i IN 1..(1 + floor(random() * (3 + mes_idx / 2.0))::int) LOOP
                    k := 1 + floor(random() * array_length(prod_id, 1))::int;
                    qtd := CASE WHEN random() < 0.85 THEN 1 ELSE 2 END;
                    INSERT INTO vendas_produtos (barbearia_id, produto_id, produto_nome, quantidade, valor_unitario, total, data, barbeiro_id)
                    VALUES (bid, prod_id[k], prod_nome[k], qtd, prod_preco[k], prod_preco[k] * qtd, d,
                            barbeiros[1 + floor(random() * array_length(barbeiros, 1))::int]);
                END LOOP;
            END IF;
        END IF;
        d := d + 1;
    END LOOP;

    -- ---------------- Despesas mensais ----------------
    m := inicio_dem;
    WHILE m <= hoje LOOP
        mes_idx := (extract(year FROM m) - 2026) * 12 + extract(month FROM m) - 6;
        INSERT INTO despesas (barbearia_id, categoria, descricao, valor, data) VALUES
            (bid, 'ALUGUEL',   'Aluguel do salão',          3200, m + 4),
            (bid, 'CONTAS',    'Conta de luz',               round((380 + random() * 90)::numeric, 2), m + 9),
            (bid, 'CONTAS',    'Água',                       round((120 + random() * 40)::numeric, 2), m + 9),
            (bid, 'CONTAS',    'Internet e telefone',        149.90, m + 9),
            (bid, 'PRODUTOS',  'Reposição de produtos',      round((550 + mes_idx * 60 + random() * 150)::numeric, 2), m + 14),
            (bid, 'MARKETING', 'Anúncios no Instagram',      round((250 + mes_idx * 30)::numeric, 2), m + 2),
            (bid, 'IMPOSTOS',  'Simples Nacional (DAS)',     round((780 + mes_idx * 140 + random() * 80)::numeric, 2), m + 19);
        m := (m + interval '1 month')::date;
    END LOOP;
    INSERT INTO despesas (barbearia_id, categoria, descricao, valor, data) VALUES
        (bid, 'EQUIPAMENTOS', 'Máquina de corte profissional', 899.00, date '2026-08-12'),
        (bid, 'EQUIPAMENTOS', 'Cadeira de barbeiro',           2450.00, date '2026-10-03');

    RAISE NOTICE 'Dados de demonstração criados para a barbearia %', bid;
END $$;
