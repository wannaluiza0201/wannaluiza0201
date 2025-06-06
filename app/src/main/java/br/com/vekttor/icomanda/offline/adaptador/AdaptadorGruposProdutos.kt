package br.com.vekttor.icomanda.offline.adaptador

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import android.graphics.drawable.PictureDrawable
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.Grupos
import com.caverock.androidsvg.SVG
import java.io.File
import java.io.FileInputStream
/**
 * Adaptador responsável por exibir os grupos de produtos em um RecyclerView.
 *
 * @param grupos Lista de grupos de produtos.
 * @param quantidadeColunas Define o layout (largura, altura, texto) com base no número de colunas.
 * @param context Contexto necessário para carregar imagens locais (SVG, PNG, etc.).
 */
class AdaptadorGruposProdutos(
    private val grupos: Grupos,
    private val quantidadeColunas: Int,
    private val context: Context
) : RecyclerView.Adapter<AdaptadorGruposProdutos.GrupoViewHolder>() {

    /**
     * Interface para capturar clique nos itens da lista.
     */
    interface AoClicarNoItem {
        fun aoClicar(grupoId: Int, grupoNome: String, grupoPizza: Int)
    }

    private var ouvinte: AoClicarNoItem? = null

    /**
     * Método para definir o ouvinte de cliques.
     */
    fun definirOuvinte(ouvinte: AoClicarNoItem) {
        this.ouvinte = ouvinte
    }

    /**
     * Cria o ViewHolder (inflando o layout do card do grupo).
     */
    override fun onCreateViewHolder(pai: ViewGroup, tipoDeVisualizacao: Int): GrupoViewHolder {
        val view = LayoutInflater.from(pai.context)
            .inflate(R.layout.card_grupos, pai, false)
        return GrupoViewHolder(view)
    }

    /**
     * Associa os dados do grupo à view correspondente.
     */
    override fun onBindViewHolder(suporte: GrupoViewHolder, posicao: Int) {
        ajustarLayout(suporte) // Ajusta tamanho com base na quantidade de colunas

        val grupo = grupos.data[posicao]
        val grupoId = grupo.id
        val nomeGrupo = grupo.nome
        val grupoPizza = grupo.pizza
        val iconGrupo = grupo.icon
        val corDeFundoGrupo = Color.parseColor(grupo.cor)

        // Aplica cor de fundo no card e na imagem
        suporte.imagemCardGrupo.setBackgroundColor(corDeFundoGrupo)
        suporte.cardViewGrupo.setCardBackgroundColor(corDeFundoGrupo)
        suporte.textoNomeGrupo.text = nomeGrupo

        // Caminho do ícone salvo localmente (dentro da pasta interna)
        val iconeArquivo = File(context.filesDir, "icones_extraidos/$iconGrupo")

        // Verifica se o arquivo existe e se o nome não está em branco
        if (iconeArquivo.exists() && iconGrupo.isNotBlank()) {
            if (iconGrupo.endsWith(".svg")) {
                try {
                    // Carrega SVG usando AndroidSVG
                    val svg = SVG.getFromInputStream(FileInputStream(iconeArquivo))
                    val pictureDrawable = PictureDrawable(svg.renderToPicture())

                    // Usa Glide para exibir o PictureDrawable (SVG convertido)
                    Glide.with(suporte.itemView.context)
                        .load(pictureDrawable)
                        .diskCacheStrategy(DiskCacheStrategy.NONE)
                        .error(R.drawable.ic_alerta_triangulo) // Ícone de erro
                        .into(suporte.imagemCardGrupo)
                } catch (e: Exception) {
                    // Se falhar ao carregar SVG, usa um ícone de fallback
                    suporte.imagemCardGrupo.setImageResource(R.drawable.ic_arrow_back)
                }
            } else {
                // Se for PNG/JPG, Glide carrega diretamente do arquivo
                Glide.with(suporte.itemView.context)
                    .load(iconeArquivo)
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .error(R.drawable.ic_alerta) // Ícone de erro
                    .into(suporte.imagemCardGrupo)
            }
        } else {
            // Se não encontrou o arquivo, mostra ícone padrão
            suporte.imagemCardGrupo.setImageResource(R.drawable.ic_add_24)
        }

        // Define o comportamento ao clicar em um item
        suporte.itemView.setOnClickListener {
            ouvinte?.aoClicar(grupoId, nomeGrupo, grupoPizza)
        }
    }

    /**
     * Ajusta dinamicamente o tamanho do card com base na quantidade de colunas.
     */
    private fun ajustarLayout(suporte: GrupoViewHolder) {
        val (largura, altura, tamanhoTexto) = when (quantidadeColunas) {
            2 -> Triple(300, 350, 24)
            3 -> Triple(200, 250, 18)
            else -> Triple(140, 200, 12)
        }

        // Aplica dimensões no card e tamanho do texto
        suporte.cardViewGrupo.layoutParams = suporte.cardViewGrupo.layoutParams.apply {
            width = largura
            height = altura
        }
        suporte.textoNomeGrupo.textSize = tamanhoTexto.toFloat()
    }

    /**
     * ViewHolder que contém os componentes de cada item do RecyclerView.
     */
    inner class GrupoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val textoNomeGrupo: TextView = itemView.findViewById(R.id.txtGroupName)
        val imagemCardGrupo: ImageView = itemView.findViewById(R.id.imgCardGroup)
        val cardViewGrupo: CardView = itemView.findViewById(R.id.cardViewGroups)
    }

    /**
     * Retorna o número total de itens na lista.
     */
    override fun getItemCount(): Int {
        return grupos.data.size
    }
}