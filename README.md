# Teclado IA

<img width="1672" height="941" alt="CapaTecladoIAOdorizzi" src="https://github.com/user-attachments/assets/1c1c8ba2-60f0-40fa-ab6a-a3ca2fc0a83b" />

**Um teclado Android com IA dentro.** Corrija, melhore, traduza, resuma e reescreva o que você digita, ou dite por voz, sem sair do app em que você está. Funciona com a sua chave do **Google Gemini** ou com uma **IA offline** que roda no próprio aparelho, sem servidor intermediário e sem conta.

App nativo em Kotlin + Jetpack Compose. Grátis, de código aberto e sem root.

<p align="center">
  <img src="docs/screenshots/04-assistente.jpg" width="23%" alt="Assistente: motor de IA em uso e estado do serviço">
  <img src="docs/screenshots/03-funcoes.jpg" width="23%" alt="Minhas funções: seus próprios prompts">
  <img src="docs/screenshots/01-layout.jpg" width="23%" alt="Teclado: layout Vidro Líquido">
  <img src="docs/screenshots/02-definicoes.jpg" width="23%" alt="Definições: IA, idiomas, barra e aparência">
</p>

## ✨ Destaques

- **IA em cada tecla de atalho:** Corrigir, Melhorar, Traduzir, Mudar tom, Resumir e Reescrever, aplicados direto no campo, com **Desfazer** na própria barra.
- **Ditado por voz com IA:** o texto aparece enquanto você fala e, a cada pausa, o trecho já sai pontuado e corrigido.
- **Gemini (nuvem) ou IA offline:** use a sua chave do Gemini ou um modelo local (como o Gemma), que funciona sem internet. A chave fica guardada com criptografia no aparelho.
- **Minhas Funções:** crie os seus próprios prompts, escolha um emoji, fixe na barra e reordene arrastando.
- **4 layouts de teclado** para escolher no carrossel, cada um com tamanho e aparência próprios.
- **Ferramentas dentro do teclado:** calculadora, relógio mundial, temporizador, calendário, lembretes, captura de tela, área de transferência e **verificador de vírus** (VirusTotal).
- **Backup completo** de funções, ajustes e chaves, num único arquivo.
- **10 idiomas** na interface.

## 🧭 Duas formas de usar

1. **Barra de IA sobre o seu teclado atual** (Gboard, Samsung Keyboard etc.): aparece em qualquer campo de texto, sem trocar de teclado.
2. **Teclado próprio do app:** ative na aba **Teclado** e a IA fica dentro do teclado, junto das ferramentas e dos layouts abaixo.

## ⌨️ Os layouts

| Layout | Como é |
|---|---|
| **Vidro Líquido** | Teclas em vidro líquido, ao estilo do teclado da Google (layout Pixel). |
| **ModBoard** | Teclas sólidas, com o visual do teclado ModBoard e a sua IA nos atalhos. |
| **ColorBoard** | Visual claro e arejado, e você escolhe a cor de cada parte em Aparência. |
| **RGB** | Vidro líquido com moldura RGB que corre em volta e luz colorida embaixo de cada tecla. |

Todos começam com a transparência desligada (você ajusta do seu jeito) e guardam o próprio tamanho e aparência. Deslize no carrossel da aba **Teclado** para ver cada um e toque em **Mudar aparência** para aplicar.

## 🎹 O que o teclado faz

- **Tamanho igual ao do Gboard**, com ajuste livre de altura, espaços e margens. Segure o **Enter** e arraste as bordas para redimensionar na hora.
- **Sugestões e correção automática** com acentos, em qualquer app. Apagar logo após uma correção devolve a palavra original. Não funcionam em senhas, e-mails e apps de banco.
- **Acentos ao segurar a tecla**, na ordem que você definir. Os números 1 a 0 dão os símbolos do PC (`1!` `2@` `3#`...).
- **Modo gestos:** deslizar na barra de espaço move o cursor; deslizar em apagar apaga palavra por palavra.
- **Teclas personalizáveis ao lado do espaço:** em **Personalizar tecla**, o teclado aparece com só a última fileira ativa e você escolhe qual ferramenta, botão ou símbolo fica nas teclas de emoji e de ponto, ou troca uma pela outra.
- **Área de transferência:** textos, links e prints copiados ou recortados aparecem na barra para colar, com miniatura do print.
- **Barra de cima reorganizável:** segure um item e arraste; segure uma ferramenta para fixá-la na barra.
- **Verificar vírus:** cole um link ou escolha um arquivo (APK, ZIP, RAR, EXE, PDF, Word, Excel, MP3... até 650 MB) e veja a lista de antivírus do VirusTotal, direto no teclado. Precisa de uma chave de API gratuita do VirusTotal (exige conta).
- **Emojis**, **calculadora**, **relógio mundial** com alarme, **temporizador**, **calendário** e **lembretes** com data e hora.
- Em campos de senha e apps de banco, a barra de IA some.

## ⚡ A barra de IA

- **Corrigir** — ortografia, gramática e pontuação, sem mudar o sentido.
- **Melhorar** — deixa o texto mais claro e natural.
- **Traduzir** — para o idioma configurado em Definições.
- **Mudar tom** — 8 tons: Profissional, Amigável, Casual, Formal, Romântico, Direto, Educado, Criativo.
- **Resumir** — preserva as informações essenciais. Corrigir, Melhorar, Resumir e Mudar tom mantêm o idioma do texto: o app reconhece o idioma em que você escreveu (sem internet) e avisa a IA.
- **Reescrever** — reescreve seguindo uma instrução padrão.
- **Voz** — ditado em tempo real, com correção a cada pausa.

Tocar em qualquer atalho aplica o resultado direto no campo. A barra sobre o seu teclado atual é arrastável, lembra a posição e tem um modo minimizado.

## 🧩 Minhas Funções

Prompts personalizados, feitos por você.

- Puxe a barra para baixo, ou toque no chip **✨ IA**, para trocar os atalhos padrão pelas suas próprias funções, na mesma barra.
- Segure o chip **✨ IA** por 2 segundos para ir direto ao app, já na aba Funções.
- Crie, edite, duplique, reordene (arraste o card) e exclua quantas quiser.
- Escolha qualquer emoji como ícone — pelas categorias prontas (sugestões, rostos, objetos, natureza, comida) ou abrindo o teclado de emoji do próprio aparelho para usar qualquer um que exista no sistema.
- Marque **Fixar na barra** para o atalho aparecer sempre entre os primeiros.

## 💾 Backup

Tudo o que você configurou fica num único arquivo, e não preso a um aparelho só.

- Em **Definições › Backup**, exporte de uma vez as suas funções, todos os ajustes do app e do teclado e as chaves de API (Gemini e VirusTotal) para um arquivo `.json` salvo na pasta **Downloads**.
- Atenção: as chaves vão no arquivo em texto simples. Guarde-o em lugar seguro e não o compartilhe.
- Restaure a partir de um arquivo salvo antes. O app pede confirmação, já que substitui o que está configurado.
- Sem nuvem, sem conta: o arquivo é seu, para guardar ou transferir como preferir.

## 🎨 Interface

- **Material 3**, com tema Escuro, Claro ou Sistema.
- Altura da barra flutuante ajustável em três tamanhos (Compacta, Normal, Expandida), com **preview ao vivo** mostrando o tamanho real antes de confirmar.
- Três modos de animação — Completa, Suave ou Desligada — cobrindo desde a troca de abas até os menus de Ajustes e a entrada da barra sobre o teclado.
- Onboarding na primeira abertura (permissões necessárias) e uma tela de Novidades a cada versão nova instalada.

## 🌍 10 idiomas

🇧🇷 Português (Brasil) · 🇵🇹 Português (Portugal) · 🇺🇸 English · 🇪🇸 Español · 🇷🇴 Română · 🇫🇷 Français · 🇨🇳 中文 · 🇯🇵 日本語 · 🇰🇷 한국어 · 🇮🇳 हिन्दी

O idioma da interface é independente do idioma que a IA usa para responder — esse último fica configurado à parte, em Ajustes.

## 📱 Compatibilidade

| | |
|---|---|
| **Android** | 8.0 (API 26) até o mais recente · o modo IA offline pede um aparelho ARM de 64 bits |
| **Stack** | Kotlin · Jetpack Compose · Material 3 · Coroutines · DataStore |
| **Root** | Não é necessário |

## 🔐 Acessibilidade, sem ser ferramenta de acessibilidade

A barra existe graças a um `AccessibilityService` — é o único jeito de desenhar um overlay que sabe a altura do teclado e consegue ler e substituir o texto do campo focado em *qualquer* app. Mesmo assim, o serviço **não declara `isAccessibilityTool="true"`**, porque o app não é uma ferramenta de acessibilidade: usa o escopo mínimo possível (4 tipos de evento) e nunca registra o que é digitado — nada sai do aparelho até você tocar em um atalho.

Sem essa permissão ativada, o app avisa exatamente o que falta, com um botão que leva direto à tela de ativação nos Ajustes do Android.

## 📴 Modo IA offline

Em **Ajustes › Inteligência artificial** você escolhe quem responde: o **Gemini** (nuvem) ou um **modelo que roda no próprio aparelho**, sem internet e sem enviar texto a ninguém.

- **Baixar**: três modelos prontos — Gemma 3 1B (GGUF, leve), Gemma 4 E2B e Gemma 4 E4B — baixados pelo Android e continuando em segundo plano.
- **Importar**: escolha um arquivo `.litertlm` ou `.gguf` que você já tenha. O formato é reconhecido pelo conteúdo do arquivo, que é conferido e copiado para dentro do app.
- **Temperatura** ajustável, como no Gemini, e botão para **testar o modelo**.
- Escolher um modelo já liga o modo offline na barra inteira. No topo do **Assistente** aparecem os dois motores: o que está em uso (e pronto) fica azul e **Online**; o outro fica apagado e **Offline**, em amarelo, assim como um motor escolhido mas sem chave ou sem modelo. Toque no apagado para ligá-lo; segure em qualquer um para ir direto à configuração dele.
- Dois motores: [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM), da Google, para `.litertlm`, e [llama.cpp](https://github.com/ggml-org/llama.cpp) (pela biblioteca Llamatik) para `.gguf`. Não abre `.bin` nem `.task`. Arquiteturas muito novas podem não ser aceitas pelo llama.cpp embutido.
- O primeiro pedido demora mais porque o modelo precisa ser carregado; depois de alguns minutos sem uso, ele sai da memória. Modelos grandes pedem bastante memória e podem ser lentos em celulares simples.
- Se o modelo offline falhar, o texto **não** é enviado ao Gemini por conta própria: o erro aparece na tela.

## 🔑 Gemini API Key

A chave é sua, criada de graça no [Google AI Studio](https://aistudio.google.com/app/apikey), colada em **Ajustes › Inteligência artificial › Gemini** e cifrada com **AES/GCM** no **Android Keystore** do próprio aparelho — nunca sai daí, nunca é enviada para nenhum servidor além da própria API do Google. Sem chave configurada, o app abre e funciona normalmente; só os atalhos de IA ficam à espera dela.

## 🔄 Atualizações

Em **Ajustes › Atualizações** o app procura uma versão nova nos *releases* deste repositório do GitHub — sem servidor próprio e sem custo. Ao abrir o app (no máximo a cada 12 horas, e dá para desligar), ele consulta a API pública do GitHub; se houver versão mais nova, um aviso aparece no topo do Assistente e a tela de atualização mostra o que mudou. Se uma versão nova sair, o app avisa também por **notificação** (no Android 13+ pede a permissão de notificações; dá para desligar o aviso). A verificação em segundo plano roda pelo próprio serviço de acessibilidade, no máximo a cada 12 horas, e cada versão avisa uma vez só. O botão **Atualizar agora** baixa o APK dentro do app e entrega ao instalador do Android, que pede a sua confirmação; na primeira vez é preciso permitir que o TecladoIA "instale apps desconhecidos" (por isso o app declara a permissão `REQUEST_INSTALL_PACKAGES`). O Android só aceita o arquivo se vier assinado com a mesma chave do app. O download pelo navegador continua como alternativa. Como trocar o APK obriga o Android a encerrar o app, depois da instalação o app tenta reabrir sozinho e, como o Android costuma bloquear isso, mostra a notificação "TecladoIA atualizado": é só tocar para voltar. A tela de atualização traz ainda o link do repositório (abrir, ver todas as versões e compartilhar).

Para publicar uma atualização: aumente o `versionCode` e o `versionName`, gere o APK de release assinado, crie um *release* com tag no formato `v1.3.8` e anexe o APK (um arquivo com `release` no nome é o preferido).

## 🔒 Privacidade

- O texto só sai do aparelho quando você toca em um atalho de IA — vai direto para a API do Gemini, com a sua própria chave.
- Sem servidor intermediário, sem analytics, sem telemetria. A única consulta que não é a IA é a busca por atualização, feita no GitHub (opcional, pode ser desligada); ela não envia dados seus.
- Backup automático de conta desligado (`allowBackup="false"`); o backup de funções (acima) é manual e local, por escolha sua.

## 🛠️ Solução de problemas

**Xiaomi, Redmi, Poco, Oppo, Realme, OnePlus ou vivo: o serviço desliga sozinho.** O sistema encerra apps em segundo plano. Em **Ajustes › Permissões** o app tem atalhos para isso: ative o *início automático*, deixe a bateria do app como *Sem restrições*, trave o app na tela de recentes e desative/ative a acessibilidade de novo. Se o Android bloquear a opção (“configuração restrita”), abra *Informações do app › ⋮ › Permitir configurações restritas*.

**O banco pediu para desinstalar o app.** Alguns bancos (como o Nubank) recusam abrir com qualquer serviço de acessibilidade instalado fora da Play Store ligado. Nos apps de banco e pagamento conhecidos a barra já fica desligada por padrão — a lista é editável em **Ajustes › Apps em geral** —, mas a decisão de abrir é do banco: desative o serviço antes de usar o app dele e reative depois (há um botão para isso em **Ajustes › Permissões**).

**“Gemini temporariamente indisponível”.** São picos de alta demanda nos servidores do Google (erro 503), que atingem um modelo de cada vez. O app tenta outros modelos sozinho; se persistir, aguarde alguns minutos.

**Play Protect bloqueou a instalação.** O Google bloqueia por padrão apps com serviço de acessibilidade instalados fora da Play Store. É uma regra do sistema, não um aviso sobre o conteúdo do app.

## 🙏 Créditos

- **[WM Keyboard](https://github.com/wasi-master/wmkeyboard)** · MIT — referência para a ideia do vidro líquido do teclado (fundo amostrado pelas teclas, lente na borda e fio de luz). O shader do TecladoIA é próprio.
- **[Google Gemini API](https://ai.google.dev/)** — o modelo de linguagem por trás de todos os atalhos de IA, usado com a chave gratuita que cada pessoa cria no [Google AI Studio](https://aistudio.google.com/app/apikey).
- **[LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM)** · Apache License 2.0 — o motor que roda os modelos offline no aparelho.
- **[llama.cpp](https://github.com/ggml-org/llama.cpp)** (MIT) pela biblioteca **[Llamatik](https://github.com/ferranpons/Llamatik)** (MIT) — o motor que roda os arquivos `.gguf` no aparelho.
- **Modelos oferecidos para baixar** — Gemma 4 (Google DeepMind, Apache 2.0), pela [comunidade LiteRT no Hugging Face](https://huggingface.co/litert-community), e Gemma 3 1B (Google, licença Gemma) em GGUF pelo [Unsloth](https://huggingface.co/unsloth/gemma-3-1b-it-GGUF).
- **[skydoves/compose-animations](https://github.com/skydoves/compose-animations)** · Apache License 2.0 — catálogo de referência para as animações do app: a expansão com limites compartilhados dos menus e a entrada/saída suave da barra e das trocas de aba.

## 👤 Autor

Feito por **[@odorizzioficial](https://www.youtube.com/@odorizzioficial)**.

📺 [YouTube](https://www.youtube.com/@odorizzioficial) · 💻 [GitHub](https://github.com/odorizzioficial)

## 📄 Licença

Distribuído sob a licença MIT. Veja [LICENSE](LICENSE).

### Área de transferência, calculadora e layouts

- **Área de transferência:** guarda textos, códigos e fotos copiados (só no aparelho). Dá para fixar itens, apagar um por um ("Selecionar") ou tudo de uma vez, e escolher a limpeza automática (nunca, 1 hora, 24 horas, 7 ou 30 dias) em **Teclado › Área de transferência**. Itens fixados nunca são apagados sozinhos, e cópias marcadas como sensíveis não são guardadas.
- **Calculadora científica:** opcional (desligada por padrão) em **Teclado › Calculadora**: sin, cos, tan, asin/acos/atan, ln, log, √, ∛, xʸ, n!, π, e, graus/radianos.
- **Layouts:** *Vidro Líquido* e *ModBoard* (teclas sólidas no estilo do Gboard), com a sua IA nos atalhos.

### Créditos do dicionário do teclado

As sugestões, a correção e a digitação por deslizar usam listas de palavras geradas com o [wordfreq](https://github.com/rspeer/wordfreq) (Robyn Speer; dados combinados de várias fontes, licença **CC BY-SA 4.0**), que inclui listas derivadas do projeto [FrequencyWords](https://github.com/hermitdave/FrequencyWords) (Hermit Dave, legendas do OpenSubtitles).

### Shizuku (opcional)
Na lista de permissões há uma linha opcional do [Shizuku](https://shizuku.rikka.app/) (Rikka, licença Apache 2.0, bibliotecas `dev.rikka.shizuku`) que ativa de uma vez microfone, notificações, instalação de atualização, bateria, acessibilidade e o teclado. Sem o Shizuku nada muda: cada permissão continua sendo pedida pelas telas do Android.

### Botões de texto pronto
Em Ferramentas > Botões o teclado guarda textos prontos (Pix, e-mail, endereço...). Toque no botão para inserir, ou digite o atalho (padrão `?nome`, ex.: `?pix`) e dê espaço: o atalho vira o texto. Segurar o Enter ou usar Ferramentas > Ajustar, Tamanho e Aparência muda o teclado ali mesmo.

### Layouts
Vidro Líquido, ModBoard, ColorBoard (você escolhe a cor de tudo em Aparência) e RGB (vidro líquido com moldura colorida animada e luz embaixo de cada tecla). Cada layout guarda o próprio tamanho e aparência. Segurar o Enter redimensiona o teclado arrastando as bordas, como no Gboard.
