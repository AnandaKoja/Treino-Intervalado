# Treino Intervalado: app Android

App de treino intervalado com avisos falados. Funciona com a tela bloqueada e permite gravar a sua própria voz em cada aviso.

## O que ele faz
- Treinos com **blocos** que se repetem (ex.: 8 min de corrida + 1 min de caminhada, 3 vezes), mais aquecimento e desaquecimento.
- Cada etapa tem nome, minutos, segundos e uma **fala do aviso**.
- A fala sai pela voz do celular. Se você tocar em **Gravar voz**, o app usa a sua gravação no lugar dela.
- Bipe antes do aviso, bipes nos últimos 3 segundos e a rodada falada ("rodada 2 de 3") podem ser ligados ou desligados.
- Roda em segundo plano, com uma notificação que tem os botões **Pausar, Pular e Parar**.
- Abaixa o volume da música enquanto fala.
- Guarda vários treinos no celular.

## Como gerar o arquivo de instalação (.apk) de graça pelo GitHub

1. Crie uma conta gratuita em **github.com**.
2. Clique em **+** (canto superior direito) e depois em **New repository**. Dê o nome `treino-intervalado`, marque **Public** e clique em **Create repository**.
3. Na página do repositório, clique em **uploading an existing file** (ou **Add file → Upload files**).
4. No computador, descompacte o zip e abra a pasta `TreinoIntervalado`. Selecione **tudo o que está dentro dela** e arraste para a página do GitHub. Clique em **Commit changes**.
   - No Mac a pasta `.github` fica oculta. Aperte **Cmd + Shift + .** para ela aparecer e inclua ela na seleção.
5. Abra a aba **Actions**. A tarefa **Gerar APK** começa sozinha e leva uns 5 minutos.
   - Se não aparecer nada em Actions, clique em **set up a workflow yourself**, cole o conteúdo do arquivo `.github/workflows/gerar-apk.yml` e clique em **Commit changes**.
6. Quando aparecer o ✅ verde, clique na tarefa. Lá embaixo, em **Artifacts**, baixe **TreinoIntervalado-apk**. É um zip com o arquivo `app-debug.apk` dentro.

## Como instalar no celular
1. Mande o `app-debug.apk` para o celular (e-mail para você mesma, Google Drive ou WhatsApp).
2. Toque no arquivo no celular e permita **instalar apps desta fonte** quando o Android pedir.
3. Se o Play Protect avisar "app não verificado", toque em **Mais detalhes → Instalar mesmo assim**. Ele avisa porque o app não veio da Play Store.
4. No primeiro treino, permita as **notificações**.
5. Samsung, Xiaomi e Motorola às vezes fecham apps em segundo plano. Se o app parar de avisar, vá em **Configurações → Apps → Treino Intervalado → Bateria** e escolha **Sem restrições**.

## Se a voz do celular não falar português
Toque em **Configurar voz do celular** no app e baixe **Português (Brasil)** no "Mecanismo de conversão de texto em voz do Google". Ou grave a sua própria voz em cada etapa.

## Para mudar o app depois
Peça as mudanças ao Claude, substitua os arquivos no GitHub (Add file → Upload files) e baixe o novo APK em Actions. Ele se instala por cima do anterior e os seus treinos continuam salvos.
