INSERT INTO setores (id, nome, sigla) VALUES
    (1, 'Tecnologia da Informação', 'COTIC'),
    (2, 'Manutenção e Infraestrutura', 'MANUT');

INSERT INTO categorias (id, nome, descricao, setor_id) VALUES
    (1, 'Computadores e projetores', 'Suporte a computadores, projetores e periféricos.', 1),
    (2, 'Rede e Wi-Fi', 'Problemas de conectividade, rede cabeada e Wi-Fi.', 1),
    (3, 'Instalações elétricas', 'Reparos em tomadas, iluminação e instalações elétricas.', 2),
    (4, 'Mobiliário e estrutura', 'Reparos em mobiliário e estrutura física.', 2);

INSERT INTO usuarios (id, nome, email, matricula, tipo, setor_id) VALUES
    (1, 'Ana Solicitante', 'ana.solicitante@ifrn.edu.br', '20260001', 'SOLICITANTE', NULL),
    (2, 'Bruno Solicitante', 'bruno.solicitante@ifrn.edu.br', '20260002', 'SOLICITANTE', NULL),
    (3, 'Carla Tecnica', 'carla.tecnica@ifrn.edu.br', 'SERV001', 'TECNICO', 1),
    (4, 'Diego Tecnico', 'diego.tecnico@ifrn.edu.br', 'SERV002', 'TECNICO', 2);

ALTER TABLE setores ALTER COLUMN id RESTART WITH 3;
ALTER TABLE categorias ALTER COLUMN id RESTART WITH 5;
ALTER TABLE usuarios ALTER COLUMN id RESTART WITH 5;
