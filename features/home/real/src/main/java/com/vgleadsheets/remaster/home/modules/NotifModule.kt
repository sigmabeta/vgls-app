package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.notif.NotifCategory
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.remaster.home.HOME_LOADING_ITEM_COUNT
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.strings.VglsStringId
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.NotifListModel
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.home.asSectionStates
import net.sigmabeta.sage.ui.StringProvider

@Inject
class NotifModule(
    private val notifManager: NotifManager,
    private val actionDeserializer: ActionDeserializer,
    private val stringProvider: StringProvider,
) : HomeModule {
    override val id = "NotifModule"
    override val priority = Priority.HIGHEST.ordinal
    override val showHeader = false
    override val singleItemAsCard = true
    override val loadingType = LoadingType.NOTIF
    override val loadingItemCount = HOME_LOADING_ITEM_COUNT

    override fun state() = notifManager
        .notifState
        .map { it.notifs.values.toList() }
        .map { notifs ->
            HomeModuleSection(
                title = "",
                items = notifs.map { notif ->
                    val title = stringProvider.getString(notif.title)
                    NotifListModel(
                        dataId = notif.id,
                        title = title,
                        description = notif.description,
                        actionLabel = notif.actionLabel,
                        action = actionDeserializer.recreateAction(notif.action),
                        isError = notif.category == NotifCategory.ERROR,
                        dismissDescription = stringProvider.getString(VglsStringId.ACCY_CDESC_NOTIF_DISMISS),
                    )
                }.toImmutableList(),
            ).takeIf { notifs.isNotEmpty() }
        }
        .asSectionStates(id)
}
