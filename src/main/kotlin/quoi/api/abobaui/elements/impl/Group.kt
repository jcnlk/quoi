package quoi.api.abobaui.elements.impl

import quoi.api.abobaui.constraints.Constraints
import quoi.api.abobaui.constraints.impl.size.Bounding
import quoi.api.abobaui.elements.BlankElement
import quoi.api.abobaui.elements.ElementScope

open class Group(constraints: Constraints) : BlankElement(constraints) {
    init {
        if (constraints.width.undefined()) constraints.width = Bounding
        if (constraints.height.undefined()) constraints.height = Bounding
    }
}

open class RefreshableGroup(
    constraints: Constraints,
    private val builder: ElementScope<RefreshableGroup>.() -> Unit
) : Group(constraints) {

    // callbacks from the builder expire on refresh even though the group stays attached
    private var contentScope: ContentScope? = null

    private inner class ContentScope : ElementScope<RefreshableGroup>(this@RefreshableGroup) {
        private val attachment = operationAttachment

        override fun isCurrent() = contentScope === this && attachment == operationAttachment
    }

    fun refresh() {
        val scope = ContentScope()
        contentScope = scope
        if (children.isNullOrEmpty()) ui.removeRetiredOperations() else removeAll()
        if (!scope.isCurrent()) return
        scope.builder()
        if (!scope.isCurrent()) return

        if (ui.initialised) {
            children?.forEach { it.init() }
        }

        redraw()
    }
}

fun ElementScope<*>.refreshableGroup(
    constraints: Constraints,
    block: ElementScope<RefreshableGroup>.() -> Unit = {}
): RefreshableGroup {
    val group = RefreshableGroup(constraints, block)
    this.element.addElement(group)
    group.refresh()
    return group
}
