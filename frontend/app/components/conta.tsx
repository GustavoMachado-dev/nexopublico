import { useEffect, useState, type InputHTMLAttributes, type ReactNode } from "react";
import { Form, Link, useFetcher, useLocation, useNavigation, useRouteLoaderData } from "react-router";
import type { loader as rootLoader } from "~/root";
import { CHAVE_TAMANHO_TEXTO, fonteDaRaiz, TAMANHOS_TEXTO, type TamanhoTexto } from "~/lib/exibicao";
import { nascimentoMaximo, PERFIS, UFS } from "~/lib/perfil";
import type { PerfilConta, TipoSeguimento } from "~/types/conta";
import { Selecao } from "./controles";
import { IconeAlerta, IconeChave, IconeDocumento, IconeInfo, IconeSino } from "./icones";

/*
 * Peças dos formulários de conta. Os formulários são <Form method="post"> e funcionam sem JavaScript: a action
 * responde com a próxima etapa (código, senha nova) ou com o erro, e a página é desenhada de novo.
 */

/** Limites de PoliticaSenha no backend. */
export const SENHA_MINIMO = 10;
export const SENHA_MAXIMO = 128;

/**
 * Telas de acesso (entrar, cadastro, recuperar senha). Com `painel`, duas metades da grade (6 + 6): à esquerda, o
 * painel da marca com o que a conta permite; à direita, o formulário. No celular, o formulário vem primeiro.
 */
export function CartaoConta({
  titulo,
  descricao,
  children,
  rodape,
  largo = false,
  etapas,
  painel = false,
}: {
  titulo: string;
  descricao?: ReactNode;
  children: ReactNode;
  rodape?: ReactNode;
  largo?: boolean;
  etapas?: { titulos: string[]; atual: number };
  painel?: boolean;
}) {
  const formulario = (
    <div className="flex flex-col justify-center p-6 sm:p-9">
      {etapas && <Etapas {...etapas} />}
      <h1 className="text-2xl font-semibold tracking-tight">{titulo}</h1>
      {descricao && <div className="suave mt-3 text-sm text-pretty">{descricao}</div>}
      <div className="mt-6">{children}</div>
      {rodape && <div className="suave mt-6 space-y-1 border-t border-slate-200 pt-6 text-sm dark:border-slate-700">{rodape}</div>}
    </div>
  );
  if (!painel) {
    return (
      <div className={`mx-auto py-6 ${largo ? "max-w-2xl" : "max-w-md"}`}>
        <div className="cartao">{formulario}</div>
      </div>
    );
  }
  return (
    <div className="mx-auto max-w-5xl py-6">
      <div className="cartao grid overflow-hidden lg:grid-cols-2">
        <div className="lg:order-2">{formulario}</div>
        <PainelConta />
      </div>
    </div>
  );
}

/** O que a conta permite, sobre o verde da marca. Os dados do site são abertos: a conta só acrescenta comodidades. */
function PainelConta() {
  const itens = [
    { Icone: IconeSino, titulo: "Seguir e ser avisado", texto: "Deputados, proposições e temas: as novidades chegam por e-mail, na frequência que você escolher." },
    { Icone: IconeDocumento, titulo: "Guardar relatórios", texto: "Os relatórios gerados com IA ficam salvos na sua conta." },
    { Icone: IconeChave, titulo: "Chave de API pessoal", texto: "Para usar a API do NexoPúblico em seus próprios programas." },
  ];
  return (
    <aside className="relative flex flex-col gap-6 overflow-hidden bg-linear-to-br from-marca-800 to-marca-950 p-6 text-white sm:p-9 lg:order-1">
      {/* Faixa amarela no alto, como a do logo. */}
      <span className="absolute inset-x-0 top-0 h-1 bg-ouro-400" aria-hidden="true" />
      <div className="flex items-center gap-3">
        <img src="/marca/emblema.webp" alt="" width={44} height={44} className="size-11 rounded-lg bg-white/95 p-1" />
        <span className="text-xl font-extrabold tracking-tight">
          Nexo<span className="text-ouro-300">Público</span>
        </span>
      </div>
      <p className="text-lg font-medium text-pretty text-marca-50">Gastos, votos e projetos da Câmara, com a fonte de cada número.</p>
      <ul className="flex flex-col gap-6">
        {itens.map(({ Icone, titulo, texto }) => (
          <li key={titulo} className="flex gap-3">
            <span className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-white/10 text-ouro-300">
              <Icone className="size-5" />
            </span>
            <span className="flex flex-col gap-0.5">
              <span className="font-semibold">{titulo}</span>
              <span className="text-sm text-marca-100">{texto}</span>
            </span>
          </li>
        ))}
      </ul>
      <p className="mt-auto border-t border-white/15 pt-6 text-sm text-marca-100">
        Todos os dados do site continuam abertos sem conta.
      </p>
    </aside>
  );
}

/** Erro de um campo: aparece abaixo dele, em vermelho, e marca o campo como inválido. */
type ErroCampo = { erro?: string | null };

const CLASSE_INVALIDO = "border-red-400 dark:border-red-700";

function Rotulo({ id, texto, ajuda, erro }: { id: string; texto: string; ajuda?: ReactNode; erro?: string | null }) {
  return (
    <>
      <label htmlFor={id} className="text-sm font-medium">
        {texto}
      </label>
      {erro && (
        <p id={`${id}-erro`} className="order-last text-xs font-medium text-red-700 dark:text-red-300">
          {erro}
        </p>
      )}
      {ajuda && (
        <p id={`${id}-ajuda`} className="suave order-last text-xs">
          {ajuda}
        </p>
      )}
    </>
  );
}

function descritoPor(id: string, ajuda: ReactNode, erro?: string | null) {
  return [erro && `${id}-erro`, ajuda && `${id}-ajuda`].filter(Boolean).join(" ") || undefined;
}

/** Etapas de um fluxo (cadastro): números com o título, a atual em destaque. */
function Etapas({ titulos, atual }: { titulos: string[]; atual: number }) {
  return (
    <ol className="mb-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm" aria-label="Etapas">
      {titulos.map((t, i) => (
        <li key={t} className="flex items-center gap-2" aria-current={i === atual ? "step" : undefined}>
          <span
            className={`grid size-6 place-items-center rounded-full text-xs font-semibold ${
              i === atual ? "bg-destaque-700 text-white dark:bg-destaque-500 dark:text-slate-950" : i < atual ? "bg-destaque-100 text-destaque-800 dark:bg-destaque-900 dark:text-destaque-100" : "bg-slate-200 text-slate-600 dark:bg-slate-800 dark:text-slate-400"
            }`}
          >
            {i + 1}
          </span>
          <span className={i === atual ? "font-medium" : "suave"}>{t}</span>
          {i < titulos.length - 1 && <span aria-hidden="true" className="suave">›</span>}
        </li>
      ))}
    </ol>
  );
}

export function CampoConta({ rotulo, ajuda, erro, ...input }: { rotulo: string; ajuda?: ReactNode } & ErroCampo & InputHTMLAttributes<HTMLInputElement>) {
  const id = `campo-${input.name}`;
  return (
    <div className="flex flex-col gap-1">
      <Rotulo id={id} texto={rotulo} ajuda={ajuda} erro={erro} />
      <input
        id={id}
        {...input}
        className={`${input.className ?? "campo w-full"} ${erro ? CLASSE_INVALIDO : ""}`}
        aria-invalid={erro ? true : undefined}
        aria-describedby={descritoPor(id, ajuda, erro)}
      />
    </div>
  );
}

export function CampoSenha({ nome = "senha", rotulo = "Senha", nova = false, ajuda, erro }: { nome?: string; rotulo?: string; nova?: boolean; ajuda?: ReactNode } & ErroCampo) {
  return (
    <CampoConta
      erro={erro}
      rotulo={rotulo}
      name={nome}
      type="password"
      required
      maxLength={SENHA_MAXIMO}
      minLength={nova ? SENHA_MINIMO : undefined}
      autoComplete={nova ? "new-password" : "current-password"}
      ajuda={ajuda}
    />
  );
}

export function CampoEmail({ nome = "email", rotulo = "E-mail", valor, erro, ajuda }: { nome?: string; rotulo?: string; valor?: string; ajuda?: ReactNode } & ErroCampo) {
  return <CampoConta rotulo={rotulo} name={nome} type="email" required maxLength={254} autoComplete="email" defaultValue={valor} erro={erro} ajuda={ajuda} />;
}

/**
 * Nome completo, data de nascimento, UF e perfil de uso: no cadastro e na aba Perfil. `erros` vem do campo que o
 * backend apontou (nome, nascimento, uf, perfil).
 */
export function CamposPerfil({ valores, erros = {} }: { valores?: Partial<PerfilConta>; erros?: Record<string, string> }) {
  const hoje = useRouteLoaderData<typeof rootLoader>("root")?.hoje;
  return (
    <div className="flex flex-col gap-4">
      <CampoConta
        rotulo="Nome completo"
        name="nome"
        required
        maxLength={120}
        autoComplete="name"
        defaultValue={valores?.nome}
        erro={erros.nome}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <CampoConta
          rotulo="Data de nascimento"
          name="nascimento"
          type="date"
          required
          min="1900-01-01"
          max={hoje ? nascimentoMaximo(hoje) : undefined}
          autoComplete="bday"
          defaultValue={valores?.nascimento}
          erro={erros.nascimento}
        />
        <div className="flex flex-col gap-1">
          <Selecao
            nome="uf"
            rotulo="UF de residência"
            todos="Selecione"
            obrigatorio
            valor={valores?.uf ?? ""}
            opcoes={UFS.map((u) => ({ valor: u.sigla, texto: u.nome, detalhe: u.sigla }))}
          />
          {erros.uf && <p className="text-xs font-medium text-red-700 dark:text-red-300">{erros.uf}</p>}
        </div>
      </div>
      <fieldset aria-describedby={erros.perfil ? "perfil-erro" : undefined}>
        <legend className="text-sm font-medium">Perfil de uso</legend>
        {erros.perfil && (
          <p id="perfil-erro" className="mt-1 text-xs font-medium text-red-700 dark:text-red-300">
            {erros.perfil}
          </p>
        )}
        <div className="mt-2 grid gap-2 sm:grid-cols-2">
          {PERFIS.map((p) => (
            <label
              key={p.valor}
              className="flex cursor-pointer items-center gap-2.5 rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm hover:border-destaque-400 has-checked:border-destaque-600 has-checked:bg-destaque-50 dark:border-slate-700 dark:bg-slate-900 dark:has-checked:border-destaque-400 dark:has-checked:bg-destaque-950/60"
            >
              <input type="radio" name="perfil" value={p.valor} required defaultChecked={valores?.perfil === p.valor} className="accent-destaque-700" />
              <span className="font-medium">{p.titulo}</span>
            </label>
          ))}
        </div>
      </fieldset>
    </div>
  );
}

/** Código de 6 dígitos enviado por e-mail (autocomplete one-time-code: o celular pode sugeri-lo). */
export function CampoCodigo() {
  return (
    <CampoConta
      rotulo="Código de verificação"
      name="codigo"
      required
      inputMode="numeric"
      pattern="[0-9]{6}"
      maxLength={6}
      autoComplete="one-time-code"
      className="campo w-full font-mono tracking-[0.3em]"
    />
  );
}

export function MensagemConta({ tom, children }: { tom: "erro" | "aviso"; children: ReactNode }) {
  const erro = tom === "erro";
  return (
    <div
      role={erro ? "alert" : "status"}
      className={`flex items-start gap-2 rounded-lg border px-3 py-2 text-sm ${
        erro
          ? "border-red-200 bg-red-50 text-red-800 dark:border-red-900 dark:bg-red-950/50 dark:text-red-200"
          : "border-destaque-200 bg-destaque-50 text-destaque-900 dark:border-destaque-900 dark:bg-destaque-950/50 dark:text-destaque-100"
      }`}
    >
      {erro ? <IconeAlerta className="mt-0.5" /> : <IconeInfo className="mt-0.5" />}
      <span>{children}</span>
    </div>
  );
}

/** Botão de envio; desabilitado enquanto o formulário está sendo enviado (com JavaScript). */
export function BotaoEnviar({ children, perigo = false, nome, valor }: { children: ReactNode; perigo?: boolean; nome?: string; valor?: string }) {
  const enviando = useNavigation().state === "submitting";
  return (
    <button
      type="submit"
      name={nome}
      value={valor}
      disabled={enviando}
      className={perigo ? "botao border-red-300 text-red-700 hover:bg-red-50 dark:border-red-900 dark:text-red-300 dark:hover:bg-red-950" : "botao-primario disabled:opacity-60"}
    >
      {children}
    </button>
  );
}

/** Aceite dos Termos de uso e da Política de privacidade (abrem em outra aba, para não perder o formulário). */
export function CampoAceite({ erro }: ErroCampo) {
  return (
    <div className="flex flex-col gap-1">
      <label className="flex items-start gap-2.5 text-sm">
        <input type="checkbox" name="aceite" value="sim" required className="mt-0.5 accent-destaque-700" aria-invalid={erro ? true : undefined} />
        <span>
          Li e aceito os{" "}
          <Link to="/termos" target="_blank" className="link">
            Termos de uso
          </Link>{" "}
          e a{" "}
          <Link to="/privacidade" target="_blank" className="link">
            Política de privacidade
          </Link>
          .
        </span>
      </label>
      {erro && <p className="text-xs font-medium text-red-700 dark:text-red-300">{erro}</p>}
    </div>
  );
}

/**
 * Seguir um item para receber as novidades por e-mail. Não aparece com as contas desligadas.
 *
 * seguindo: estado vindo do loader (estaSeguindo), ou null sem sessão, quando o clique leva a /entrar e volta.
 * Omitido nas páginas com cache no navegador: o estado vem de /conta/seguimentos, numa consulta compartilhada
 * por todos os botões da página e refeita depois de cada envio.
 */
/** principal: a ação principal da página (botão cheio mesmo antes de seguir). */
export function BotaoSeguir({
  tipo,
  alvo = "",
  seguindo,
  descricao,
  principal = false,
}: {
  tipo: TipoSeguimento;
  alvo?: string | number;
  seguindo?: boolean | null;
  descricao: string;
  principal?: boolean;
}) {
  const raiz = useRouteLoaderData<typeof rootLoader>("root");
  const { pathname, search } = useLocation();
  const enviando = useNavigation().formAction === "/seguir";
  const consulta = useFetcher<{ chaves: string[] | null }>({ key: "seguimentos" });
  const consultar = seguindo === undefined && raiz?.contas && raiz.usuario != null;
  useEffect(() => {
    if (consultar && consulta.state === "idle" && !consulta.data) consulta.load("/conta/seguimentos");
  }, [consultar, consulta]);
  if (!raiz?.contas) return null;
  if (seguindo === undefined) seguindo = raiz.usuario ? (consulta.data?.chaves?.includes(`${tipo}:${alvo}`) ?? false) : null;
  return (
    <Form method="post" action="/seguir" preventScrollReset>
      <input type="hidden" name="tipo" value={tipo} />
      <input type="hidden" name="alvo" value={String(alvo)} />
      <input type="hidden" name="volta" value={pathname + search} />
      {seguindo && <input type="hidden" name="acao" value="deixar" />}
      <button
        type="submit"
        disabled={enviando}
        aria-pressed={seguindo ?? false}
        title={seguindo ? "Deixar de receber as novidades por e-mail" : descricao}
        className={`${seguindo || principal ? "botao-primario" : "botao"} disabled:opacity-60`}
      >
        <IconeSino className={seguindo ? "fill-current" : undefined} />
        {seguindo ? "Seguindo" : "Seguir"}
      </button>
    </Form>
  );
}

/**
 * Tamanho do texto (lib/exibicao.ts). Aplica na hora, sem recarregar, e guarda no navegador. Depende de JavaScript,
 * como a troca de tema.
 */
export function EscolhaTamanhoTexto() {
  const [atual, setAtual] = useState<TamanhoTexto>("padrao");
  useEffect(() => {
    try {
      const salvo = localStorage.getItem(CHAVE_TAMANHO_TEXTO);
      if (TAMANHOS_TEXTO.some((t) => t.valor === salvo)) setAtual(salvo as TamanhoTexto);
    } catch {
      // Sem localStorage (modo privado): fica o padrão.
    }
  }, []);
  function escolher(valor: TamanhoTexto) {
    setAtual(valor);
    document.documentElement.style.fontSize = fonteDaRaiz(valor);
    try {
      if (valor === "padrao") localStorage.removeItem(CHAVE_TAMANHO_TEXTO);
      else localStorage.setItem(CHAVE_TAMANHO_TEXTO, valor);
    } catch {
      // Sem localStorage (modo privado): vale só para esta página.
    }
  }
  return (
    <fieldset>
      <legend className="rotulo mb-2">Tamanho do texto</legend>
      <div className="trilho-segmentos max-w-xl">
        {TAMANHOS_TEXTO.map((t) => (
          <label key={t.valor} className="segmento">
            <input
              type="radio"
              name="tamanho-texto"
              value={t.valor}
              checked={atual === t.valor}
              onChange={() => escolher(t.valor)}
              className="sr-only"
            />
            <span style={{ fontSize: `${t.escala * 0.875}rem` }} aria-hidden="true" className="font-semibold">
              A
            </span>
            {t.rotulo}
          </label>
        ))}
      </div>
      <p className="suave mt-2 text-sm">Muda o texto e o espaçamento de todas as páginas neste navegador.</p>
    </fieldset>
  );
}
