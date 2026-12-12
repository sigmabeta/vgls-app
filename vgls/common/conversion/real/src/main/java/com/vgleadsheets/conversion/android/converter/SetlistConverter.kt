package com.vgleadsheets.conversion.android.converter

import com.vgleadsheets.conversion.Converter
import com.vgleadsheets.database.android.enitity.SetlistEntity
import com.vgleadsheets.model.setlist.Setlist

class SetlistConverter : Converter<Setlist, SetlistEntity> {
    override fun Setlist.toEntity() = SetlistEntity(
        id = id,
        name = name,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    override fun SetlistEntity.toModel() = Setlist(
        id = id,
        name = name,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )
}
