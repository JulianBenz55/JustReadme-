package com.aryan.reader.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import com.aryan.reader.R

// The star of the ratings. Half a star is a star with its right half broken off, so a rating has
// ten steps: the store keeps them as 0..10 ("half stars"), and RanobeDB's score is the same number.
// Tap a full star again and it breaks; tap it once more and it heals.

private const val FULL_OUTER =
    "M375.5 237 C394 237 410 247 418 264 " +
    "L477 384 C480 390 484 393 491 394 " +
    "L630 416 C651 419 665 440 665 465 " +
    "C665 476 661 485 654 492 L557 592 " +
    "C553 596 551 601 552 608 L574 745 " +
    "C578 773 556 798 527 798 C519 798 " +
    "513 796 505 792 L389 732 C384 729.5 " +
    "380 729 375.5 729 C371 729 367 729.5 " +
    "362 732 L246 792 C238 796 232 798 " +
    "224 798 C195 798 173 773 177 745 " +
    "L199 608 C200 601 198 596 194 592 " +
    "L97 492 C90 485 86 476 86 465 " +
    "C86 440 100 419 121 416 L260 394 " +
    "C267 393 271 390 274 384 L333 264 " +
    "C341 247 357 237 375.5 237 Z "

private const val FULL_INNER =
    "M375.5 335 C383 335 389 339 392 346 " +
    "L431 428 C438 442 447 448 462 450 " +
    "L551 464 C562 466 569 472 569 481 " +
    "C569 486 567 490 563 494 L500 557 " +
    "C488 569 484 579 486 595 L501 687 " +
    "C503 699 496 708 486 708 C482 708 " +
    "479 707 475 705 L400 665 C390 660 " +
    "383 657 375.5 657 C368 657 361 660 " +
    "351 665 L276 705 C272 707 269 708 " +
    "265 708 C255 708 248 699 250 687 " +
    "L265 595 C267 579 263 569 251 557 " +
    "L188 494 C184 490 182 486 182 481 " +
    "C182 472 189 466 200 464 L289 450 " +
    "C304 448 313 442 320 428 L359 346 " +
    "C362 339 368 335 375.5 335 Z "

private const val LEFT_OUTER =
    "M374.5,236.8 L369.3,237 L368,237.5 L366.6,237.5 L365.5,237.9 L363,238.1 L359.4,239.3 L353.1,242 " +
    "L348.2,244.9 L344.1,248 L341,251 L336.9,255.7 L333.9,260.2 L331,266.3 L331,266.7 L329.1,270.2 " +
    "L328.8,271.2 L328.3,271.7 L327.4,273.9 L327,274.4 L326.5,275.7 L322,284.6 L322,284.9 L321.1,286.4 " +
    "L319.2,291.1 L318.6,291.5 L316.8,295.6 L315.7,297.2 L315.7,297.5 L313.2,302.3 L313.2,302.8 L312.8,303.2 " +
    "L311.2,307.1 L310.1,308.9 L308.5,312.7 L306.7,315.8 L304.9,320.1 L304.5,320.6 L304,321.9 L301.8,326 " +
    "L299.5,331.1 L295.7,338.6 L295.7,339 L293,344 L292.3,346 L291.4,347.4 L288.5,354.1 L288,354.6 " +
    "L288,355 L286.7,357.3 L284.9,361.3 L284.4,361.8 L284.4,362.2 L281.7,367.5 L281.7,367.8 L280.6,369.6 " +
    "L280.4,370.8 L278.6,373.9 L278.3,375 L277,377.4 L275,382 L273.2,385.2 L270.9,388.4 L268.7,390.6 " +
    "L266.9,392 L262.8,393.9 L252.8,396 L249.5,396.3 L248.3,396.6 L247.1,396.6 L243.8,397.4 L242,397.4 " +
    "L240.8,397.8 L235.1,398.4 L232.1,399.2 L230.9,399.2 L229.4,399.6 L221.1,400.5 L217.7,401.4 L212.6,401.9 " +
    "L211.4,402.3 L206.7,402.8 L206.5,402.9 L203.8,403.2 L202.4,403.7 L201.1,403.7 L196.8,404.6 L195,404.6 " +
    "L193.7,405 L188.9,405.5 L187.6,405.9 L178.6,407.1 L174.3,408 L172.3,408 L169.6,408.6 L166.4,408.9 " +
    "L160.8,410 L153.6,410.9 L152.2,411.3 L146.4,412 L142.3,412.9 L140.8,412.9 L139.3,413.4 L134.8,413.8 " +
    "L130.3,414.9 L123.7,415.8 L119.3,417 L115.7,418.5 L113.7,419 L112.3,419.9 L111.7,419.9 L110.5,420.8 " +
    "L108.7,421.5 L106.5,423 L105.4,423.5 L103.3,425.3 L102.7,425.5 L99.5,428.4 L95.9,432.5 L93.9,435.2 " +
    "L93.4,436.3 L91.9,438.6 L91.4,439.9 L90.3,441.7 L87.8,448.3 L87.6,450.1 L86.9,451.6 L86.7,454.3 " +
    "L86,456.8 L86,459.5 L85.8,459.7 L86,470.3 L86.7,473 L86.9,475.6 L89.4,482.8 L90.5,485.2 " +
    "L91.4,486.4 L91.9,487.6 L94.8,492.1 L99.7,498.1 L100.9,499 L107.2,505.6 L150.7,549.2 L168.9,566.9 " +
    "L183.1,581.3 L186,583.8 L193.4,591.2 L196.4,595.6 L198.2,599.3 L199.5,604.7 L199.5,607.1 L199.7,607.3 " +
    "L199.5,612.7 L199.3,612.9 L198.8,616.7 L198.4,617.9 L198.4,619.4 L197.7,621.9 L197.7,623.5 L197.3,624.8 " +
    "L197.3,626.4 L196.8,627.5 L196.4,631.6 L195.7,633.8 L195.5,636.3 L195,637.5 L195,639 L194.1,642.6 " +
    "L194.1,644 L193.7,645.1 L193.7,646.7 L193,648.9 L192.8,651.6 L190.7,661.5 L190.3,666 L189.6,668.1 " +
    "L189.4,671.1 L188.7,673.2 L188.7,675.6 L187.8,678.6 L187.8,680.2 L187.1,682.5 L187.1,683.8 L186.7,685.2 " +
    "L186,690.6 L185.3,693 L184.4,699.6 L184,700.8 L184,702 L183.1,706.2 L182.8,709.1 L182.4,710.2 " +
    "L182.2,712.9 L181.5,715.4 L181.5,717 L180.6,720.6 L180.4,723.5 L179,729.8 L179,731.6 L177.9,736.3 " +
    "L177.9,737.9 L177,742 L176.5,748 L176.3,748.3 L176.5,756.1 L176.8,756.4 L177,759.5 L178.1,763.1 " +
    "L178.1,764.2 L179.2,766.7 L179.7,768.5 L183.3,775.7 L187.4,781.3 L192.3,786.4 L197.7,790.3 L204.5,793.9 " +
    "L205.1,793.9 L206.3,794.7 L206.9,794.7 L208.1,795.4 L211.7,796.5 L212.6,796.5 L214.6,797.2 L216.5,797.2 " +
    "L217.7,797.5 L220.1,797.5 L220.2,797.8 L227.9,797.8 L231.5,797.2 L233,797.2 L236,796.3 L237.2,796.3 " +
    "L240.8,795.1 L241.4,794.7 L242,794.7 L244.1,793.6 L246.4,792.9 L249.2,791.1 L251,790.6 L252.2,789.7 " +
    "L254.6,788.5 L255.2,788.2 L255.5,788.2 L257,787.3 L259.2,786.4 L264.2,783.7 L264.6,783.7 L268,781.6 " +
    "L269.3,781.1 L270.5,780.2 L272.7,779.3 L273.8,778.4 L274.5,778.4 L276.5,777.1 L278.8,776.2 L279.5,775.6 " +
    "L281.7,774.7 L282.2,774.1 L282.6,774.1 L295.7,767.5 L296.1,767.5 L297.3,766.5 L297.7,766.5 L298.2,766 " +
    "L298.6,766 L300.9,764.7 L303.1,763.8 L303.8,763.1 L304.2,763.1 L304.7,762.7 L307.8,761.3 L309,760.4 " +
    "L313.5,758.4 L316.5,756.6 L317.7,756.1 L321.9,753.9 L322.2,753.9 L325.8,751.6 L326.4,751.6 L335.1,747.1 " +
    "L335.7,746.5 L337.5,745.8 L339.6,744.4 L341.9,743.5 L347.1,740.6 L348.2,740.4 L349.5,739.5 L351.3,738.8 " +
    "L354,737 L354.9,736.8 L362.1,732.9 L367.3,730.7 L371.1,729.6 L376.3,729.3 L376.5,729.6 L380.1,729.8 " +
    "L382.8,730.7 L384.4,730.9 L388,732.5 L388.7,732.3 L388.7,731.4 L388.3,730.7 L388,729.3 L387.4,728.4 " +
    "L387.1,727.1 L386.2,725.3 L386,723.9 L385.3,722.8 L384.6,720.3 L383.1,716.5 L383.1,715.8 L382.4,714.7 " +
    "L382.2,713.4 L381.3,711.8 L381.3,711.1 L380.6,710 L380.1,708 L379.7,707.5 L379.2,705.9 L378.6,704.7 " +
    "L378.1,702.8 L375.9,696.6 L375.9,695.4 L377.9,690.6 L380.1,686.7 L380.1,686.4 L385.5,675.9 L385.5,675.6 " +
    "L388.3,670.2 L388.5,669 L390.3,665.8 L390.3,665.1 L389.4,663.6 L388.5,660.6 L387.8,659.7 L387.6,658.6 " +
    "L383.7,650.3 L383.5,649.2 L382.4,647.1 L382.4,646.5 L381.7,644.9 L380.8,643.5 L380.4,641.7 L378.6,638.4 " +
    "L378.3,637.2 L377.7,636.3 L377.2,634.7 L376.1,632.5 L374.7,624.8 L375.4,623.3 L376.1,622.6 L377.2,620.6 " +
    "L379.7,617.4 L386,607.7 L387.1,606.5 L387.1,606.2 L388.5,604.6 L389.6,602.6 L397,592.1 L398.4,590 " +
    "L398.4,589.1 L387.1,572 L386.2,571.1 L380.8,568.1 L380.1,567.5 L378.6,566.7 L376.1,564.9 L375.9,563.3 " +
    "L376.3,562.2 L376.3,561.1 L378.3,552.5 L378.3,550.5 L373.8,541.3 L373.4,540.8 L372.7,539.3 L372.7,538.6 " +
    "L375.6,534.7 L382.8,527.1 L384.9,524.4 L384,521.5 L381.5,516.3 L380.8,514.3 L381,513.4 L385.1,510.2 " +
    "L396.1,503.8 L397.3,502.8 L397.9,501.4 L399.1,500.1 L399.1,499.6 L402,494.7 L402,493.8 L401.3,492.7 " +
    "L396.1,486.1 L395.7,485.2 L389.2,477.7 L387.6,475.3 L387.6,473.9 L389.4,466.5 L389.2,466.3 L389.2,463.8 " +
    "L386.7,458.6 L386.7,457.3 L387.8,455.2 L387.8,454.8 L388.3,454.3 L391.2,447.6 L392.1,446.2 L392.3,445.1 " +
    "L393.4,443.3 L394.6,440.4 L397,435.4 L397.5,433.8 L398.4,432.5 L399.1,430.5 L400.9,427.1 L402.4,423.3 " +
    "L403.8,421 L404.2,419.4 L405.1,418.1 L406.9,413.6 L406.9,412.2 L390.3,388.8 L386.2,383.7 L384.4,381 " +
    "L384,379.8 L384,378.6 L385.8,373.5 L385.8,372.6 L386.5,371.2 L386.9,369.3 L387.4,368.5 L387.6,367.2 " +
    "L388.3,365.6 L388.3,364.9 L388.9,363.6 L389.2,362.2 L392.8,351.9 L392.8,351.2 L393.4,349.8 L393.7,348.3 " +
    "L395.2,344.2 L395.2,343.1 L394.6,342.2 L392.8,338.4 L391.9,337.2 L386.5,327.5 L385.5,326.4 L385.1,325.1 " +
    "L384.4,324.4 L384.4,323.9 L383.5,322.4 L382.8,321.7 L381.9,319.7 L378.8,314.7 L377,311.1 L377,309.5 " +
    "L377.7,308 L377.7,307.3 L386.2,285.8 L386.7,284.3 L386.7,283.1 L385.1,276.8 L385.1,275.9 L383.3,269.6 " +
    "L383.3,268.7 L382.8,267.8 L381.7,262.7 L381.3,262 L381,260 L380.6,259.1 L379.9,255.5 L378.8,252.1 " +
    "L378.3,248.7 L377.9,247.8 L377.7,246 L377.2,245.1 L376.8,242.4 L375.9,239.7 L375.6,237.7 L375.2,237 " +
    "Z "

private const val LEFT_INNER =
    "M379.9,335.6 L377.7,335.4 L376.3,335 L372.9,335 L371.8,335.4 L370.9,335.4 L366.6,337.5 L364.8,338.8 " +
    "L363,341.1 L359.4,348 L358.5,350.5 L356.1,355.5 L355.5,357 L354.6,358.4 L354,360.6 L352.2,363.8 " +
    "L349.1,371.2 L348.2,372.6 L348.2,373 L345.5,378.6 L344.7,379.5 L344.6,380.7 L342.9,383.4 L342.6,384.9 " +
    "L342,385.5 L340.5,389.3 L340.1,389.7 L339.6,391.1 L335.5,399 L335.5,399.3 L334.8,400.2 L334.2,402 " +
    "L333.7,402.6 L333.7,402.9 L332.7,404.7 L332.4,405.6 L327,416.1 L327,416.5 L326.5,417 L326.1,418.3 " +
    "L325.2,419.4 L324.7,421 L321.9,426.6 L321.3,427.1 L319.5,430.9 L318,432.9 L318,433.4 L316.8,434.7 " +
    "L316.6,435.4 L315.5,436.5 L315.3,437.2 L309.9,442.4 L305.6,445.1 L303.3,446.9 L296.6,450.1 L295,450.3 " +
    "L294.3,450.7 L292.5,451.2 L291.2,451.2 L287.1,452.1 L281.5,452.8 L280.6,453.2 L277,453.7 L274.7,454.3 " +
    "L273.2,454.3 L270.9,455 L269.1,455 L265.7,455.9 L260.6,456.4 L258.8,457 L255.5,457.3 L253.7,457.9 " +
    "L248.3,458.4 L247.1,458.8 L245.5,458.8 L242,459.5 L239.9,459.5 L238.4,460 L236.9,460 L235.1,460.4 " +
    "L232.7,460.4 L232.4,460.6 L229.7,460.9 L228.2,461.3 L226.5,461.3 L226.4,461.5 L218.4,462.2 L213.9,463.1 " +
    "L211.7,463.1 L206.5,464.2 L202.4,464.7 L200.4,465.4 L196.6,465.8 L190.3,468.4 L189.6,469 L188.3,469.6 " +
    "L184.9,472.9 L184.6,473.5 L183.5,474.8 L183.3,475.9 L182.8,476.6 L182.6,478.9 L182.4,479.2 L182.4,483.1 " +
    "L182.8,484.3 L182.8,485.5 L184.2,488.5 L185.3,489.7 L186.2,491.2 L196.8,502 L209.2,514 L209.4,514.7 " +
    "L210.3,515.2 L226.4,531.1 L228.3,532.7 L231.5,536.3 L235.5,539.9 L239,543.5 L241.1,545.3 L243.7,548 " +
    "L245.9,549.8 L250.7,554.6 L254,558.4 L254.6,559.7 L255.5,560.4 L255.8,561.1 L258.3,564.2 L258.5,565.1 " +
    "L259.7,566.5 L262.4,572.1 L262.8,572.6 L263.5,575 L264.2,576.2 L266,584 L266.2,592.9 L265.7,594.5 " +
    "L265.1,601 L264.4,603.5 L264.4,605.3 L263.9,606.2 L263.9,607.5 L263.3,610.2 L263.3,612.2 L262.6,614 " +
    "L262.6,615.8 L262.1,617.2 L262.1,618.5 L261.7,619.7 L261.7,621.5 L261.2,622.6 L260.8,626.6 L260.3,627.8 " +
    "L260.1,630.5 L259.7,631.6 L259.4,634.3 L258.8,636.8 L258.5,639.9 L258.1,640.8 L257.9,643.3 L257,646.9 " +
    "L257,648.3 L256.5,649.4 L256.3,652.3 L255.4,655.9 L254.5,662.9 L253.4,667.6 L253.4,669.3 L252.7,671.4 " +
    "L252.7,673 L251.9,675.3 L251.8,678 L251.3,679.2 L250.9,682.8 L250.7,682.9 L250.7,684.6 L250.1,685.6 " +
    "L250.1,687.5 L249.8,688.5 L250,695.1 L250.7,696.5 L251,698.4 L252.5,701 L255.4,703.8 L257.6,705.3 " +
    "L260.1,706.2 L262.4,706.5 L266.9,706.5 L269.1,706.2 L270.7,705.3 L271.8,705 L272.7,704.4 L280.1,700.8 " +
    "L280.6,700.2 L287.8,696.9 L289.4,695.7 L291.4,695.1 L291.9,694.7 L295.7,692.9 L296.4,692.1 L297.5,692 " +
    "L299.1,690.9 L300.6,690.3 L304,688.4 L309.4,685.8 L315.5,682.5 L315.9,682.5 L318.4,681 L321.3,679.5 " +
    "L322.5,678.6 L323.7,678.4 L324.3,677.7 L325.6,677.4 L328.8,675.3 L329.2,675.3 L330.6,674.1 L331,674.1 " +
    "L335.1,671.4 L338.3,670.2 L340.8,668.4 L341.1,668.4 L342.6,667.5 L345.6,666 L346.8,665.1 L347.4,665.1 " +
    "L348.3,664.5 L349.2,664.2 L350.4,663.3 L351,663.3 L351.6,662.9 L352.7,662.7 L353.1,662.2 L356.7,660.6 " +
    "L358.5,660.2 L361.7,658.8 L366.9,657.5 L370.9,657 L371.1,656.8 L372.7,656.8 L372.9,656.6 L378.1,656.6 " +
    "L378.3,656.8 L379.5,656.8 L379.7,656.6 L379.7,655.7 L378.6,654.3 L378.6,653.9 L375,647.4 L372.7,642.2 " +
    "L365.7,629.6 L365.7,627.8 L366.2,627.3 L366.4,626.2 L367.1,625.3 L367.1,624.8 L367.8,623.9 L370.7,617.6 " +
    "L371.1,617.2 L371.1,616.7 L377.7,602.9 L379.2,599 L379.7,598.4 L379.7,598.1 L381.3,595.1 L381.7,593.6 " +
    "L382.6,592 L382.6,590.3 L380.1,586.5 L379.7,585.2 L378.8,584 L377.7,582 L377.7,581.6 L374.7,576.6 " +
    "L374.7,576.2 L373.8,575 L371.8,571.2 L371.8,570.8 L370.7,569.4 L370.7,569 L365.3,559.7 L365.3,559.3 " +
    "L363.3,555.5 L361.5,552.8 L360.8,552.8 L359,554.1 L355.4,555.5 L350.1,555.9 L350,556.1 L348,556.1 " +
    "L347.7,556.4 L337.2,556.8 L336.9,557 L333.9,557 L333.6,557.3 L332.7,559.7 L332.7,560.6 L331.2,564.5 " +
    "L330.9,566.7 L330.1,568.4 L330,569.9 L329.2,571.2 L327.4,576.8 L327.4,577.5 L326.5,579.8 L326.1,582.5 " +
    "L324.9,583.7 L323.4,584.6 L322.5,584.7 L319.3,586.5 L316.8,587.5 L315.9,588.2 L314.1,588.5 L310.8,590.3 " +
    "L309.6,590.6 L308.1,591.8 L306.5,592.1 L301.5,594.8 L300.9,594.8 L300,595.6 L299.1,595.6 L298.8,595.1 " +
    "L300,593.9 L300.6,593.8 L303.1,591.8 L309.6,587.6 L313.5,584.7 L315.3,583.8 L316.5,582.8 L320.4,580.2 " +
    "L322,578.6 L323.7,570.8 L323.8,568.1 L324.3,566.9 L324.3,565.6 L325.5,560.4 L325.5,559.1 L325.8,557.9 " +
    "L326.1,555.5 L326.5,554.3 L327,551.2 L327.6,549.8 L329.7,549.6 L332.4,548.7 L333.7,548.7 L335.5,548 " +
    "L338.7,547.6 L339.6,547.1 L341.1,547.1 L342.9,546.5 L345,546.2 L346.5,545.6 L348.3,545.6 L348.6,545.3 " +
    "L350.9,545.1 L352.8,544.2 L353.4,543.1 L356.1,539.3 L360.6,531.4 L362.8,528.2 L372.9,511.3 L378.3,502.9 " +
    "L378.3,502.6 L379.9,500.2 L379.9,499.9 L385.1,491.2 L384.9,490 L383.1,487.5 L382.4,485.8 L381,484 " +
    "L380.1,482.2 L379.2,481.3 L374.7,474.1 L374.7,473.8 L373.4,472 L372.5,469.9 L369.3,465.1 L366.6,464.2 " +
    "L366.2,463.8 L364.8,463.6 L363.7,462.9 L362.6,462.7 L359.4,464 L357.4,465.4 L357,465.4 L353.7,467.5 " +
    "L352.5,467.8 L351,469 L348.6,469.9 L335.7,455.7 L336.3,455.2 L336.6,455.2 L348.6,463.8 L349.8,463.8 " +
    "L354.3,460.4 L356.3,459.3 L362.1,454.8 L363.9,454.8 L369.3,456.4 L371.1,456.4 L372,455.2 L372.9,453.2 " +
    "L375,450.3 L376.3,447.6 L377.4,446 L377.4,445.6 L378.8,443.8 L381.7,438.4 L382.6,437.2 L383.7,434.7 " +
    "L386.9,429.8 L387.4,428.4 L388.5,427.1 L388.5,426.6 L389.4,425.5 L389.4,425.1 L390.5,423.5 L390.5,423 " +
    "L391.6,421.7 L392.5,419.4 L393.2,418.8 L394.6,416.1 L396.1,413.8 L396.1,412.5 L394.1,409.5 L393.2,407.7 " +
    "L392.5,407.1 L391.4,405 L391,404.7 L387.4,399 L386.5,398.1 L386,396.9 L384,393.9 L383.3,392.4 " +
    "L374.7,379.8 L374.7,378.4 L375.6,376.8 L375.9,375.7 L378.6,369.3 L380.1,366.3 L380.4,365.1 L381.3,363.6 " +
    "L381.5,362.2 L382.2,361.3 L382.6,359.5 L383.3,358.4 L383.7,356.6 L384.6,355 L386,351.2 L388.3,346.2 " +
    "L388.3,344.4 L387.8,343.8 L387.4,342 L386.2,340.6 L386.2,340.2 L383.5,337.5 Z "

private const val BREAK_EDGE =
    "M 375.2,237 L 375.6,237.7 L 375.9,239.7 L 376.8,242.4 " +
    "L 377.2,245.1 L 377.7,246 L 377.9,247.8 L 378.3,248.7 " +
    "L 378.8,252.1 L 379.9,255.5 L 380.6,259.1 L 381,260 " +
    "L 381.3,262 L 381.7,262.7 L 382.8,267.8 L 383.3,268.7 " +
    "L 383.3,269.6 L 385.1,275.9 L 385.1,276.8 L 386.7,283.1 " +
    "L 386.7,284.3 L 386.2,285.8 L 377.7,307.3 L 377.7,308 " +
    "L 377,309.5 L 377,311.1 L 378.8,314.7 L 381.9,319.7 " +
    "L 382.8,321.7 L 383.5,322.4 L 384.4,323.9 L 384.4,324.4 " +
    "L 385.1,325.1 L 385.5,326.4 L 386.5,327.5 L 391.9,337.2 " +
    "L 392.8,338.4 L 394.6,342.2 L 395.2,343.1 L 395.2,344.2 " +
    "L 393.7,348.3 L 393.4,349.8 L 392.8,351.2 L 392.8,351.9 " +
    "L 389.2,362.2 L 388.9,363.6 L 388.3,364.9 L 388.3,365.6 " +
    "L 387.6,367.2 L 387.4,368.5 L 386.9,369.3 L 386.5,371.2 " +
    "L 385.8,372.6 L 385.8,373.5 L 384,378.6 L 384,379.8 " +
    "L 384.4,381 L 386.2,383.7 L 390.3,388.8 L 406.9,412.2 " +
    "L 406.9,413.6 L 405.1,418.1 L 404.2,419.4 L 403.8,421 " +
    "L 402.4,423.3 L 400.9,427.1 L 399.1,430.5 L 398.4,432.5 " +
    "L 397.5,433.8 L 397,435.4 L 394.6,440.4 L 393.4,443.3 " +
    "L 392.3,445.1 L 392.1,446.2 L 391.2,447.6 L 388.3,454.3 " +
    "L 387.8,454.8 L 387.8,455.2 L 386.7,457.3 L 386.7,458.6 " +
    "L 389.2,463.8 L 389.2,466.3 L 389.4,466.5 L 387.6,473.9 " +
    "L 387.6,475.3 L 389.2,477.7 L 395.7,485.2 L 396.1,486.1 " +
    "L 401.3,492.7 L 402,493.8 L 402,494.7 L 399.1,499.6 " +
    "L 399.1,500.1 L 397.9,501.4 L 397.3,502.8 L 396.1,503.8 " +
    "L 385.1,510.2 L 381,513.4 L 380.8,514.3 L 381.5,516.3 " +
    "L 384,521.5 L 384.9,524.4 L 382.8,527.1 L 375.6,534.7 " +
    "L 372.7,538.6 L 372.7,539.3 L 373.4,540.8 L 373.8,541.3 " +
    "L 378.3,550.5 L 378.3,552.5 L 376.3,561.1 L 376.3,562.2 " +
    "L 375.9,563.3 L 376.1,564.9 L 378.6,566.7 L 380.1,567.5 " +
    "L 380.8,568.1 L 386.2,571.1 L 387.1,572 L 398.4,589.1 " +
    "L 398.4,590 L 397,592.1 L 389.6,602.6 L 388.5,604.6 " +
    "L 387.1,606.2 L 387.1,606.5 L 386,607.7 L 379.7,617.4 " +
    "L 377.2,620.6 L 376.1,622.6 L 375.4,623.3 L 374.7,624.8 " +
    "L 376.1,632.5 L 377.2,634.7 L 377.7,636.3 L 378.3,637.2 " +
    "L 378.6,638.4 L 380.4,641.7 L 380.8,643.5 L 381.7,644.9 " +
    "L 382.4,646.5 L 382.4,647.1 L 383.5,649.2 L 383.7,650.3 " +
    "L 387.6,658.6 L 387.8,659.7 L 388.5,660.6 L 389.4,663.6 " +
    "L 390.3,665.1 L 390.3,665.8 L 388.5,669 L 388.3,670.2 " +
    "L 385.5,675.6 L 385.5,675.9 L 380.1,686.4 L 380.1,686.7 " +
    "L 377.9,690.6 L 375.9,695.4 L 375.9,696.6 L 378.1,702.8 " +
    "L 378.6,704.7 L 379.2,705.9 L 379.7,707.5 L 380.1,708 " +
    "L 380.6,710 L 381.3,711.1 L 381.3,711.8 L 382.2,713.4 " +
    "L 382.4,714.7 L 383.1,715.8 L 383.1,716.5 L 384.6,720.3 " +
    "L 385.3,722.8 L 386,723.9 L 386.2,725.3 L 387.1,727.1 " +
    "L 387.4,728.4 L 388,729.3 L 388.3,730.7 L 388.7,731.4 "

private const val RIGHT_REGION =
    "M 375.2,237 L 375.6,237.7 L 375.9,239.7 L 376.8,242.4 " +
    "L 377.2,245.1 L 377.7,246 L 377.9,247.8 L 378.3,248.7 " +
    "L 378.8,252.1 L 379.9,255.5 L 380.6,259.1 L 381,260 " +
    "L 381.3,262 L 381.7,262.7 L 382.8,267.8 L 383.3,268.7 " +
    "L 383.3,269.6 L 385.1,275.9 L 385.1,276.8 L 386.7,283.1 " +
    "L 386.7,284.3 L 386.2,285.8 L 377.7,307.3 L 377.7,308 " +
    "L 377,309.5 L 377,311.1 L 378.8,314.7 L 381.9,319.7 " +
    "L 382.8,321.7 L 383.5,322.4 L 384.4,323.9 L 384.4,324.4 " +
    "L 385.1,325.1 L 385.5,326.4 L 386.5,327.5 L 391.9,337.2 " +
    "L 392.8,338.4 L 394.6,342.2 L 395.2,343.1 L 395.2,344.2 " +
    "L 393.7,348.3 L 393.4,349.8 L 392.8,351.2 L 392.8,351.9 " +
    "L 389.2,362.2 L 388.9,363.6 L 388.3,364.9 L 388.3,365.6 " +
    "L 387.6,367.2 L 387.4,368.5 L 386.9,369.3 L 386.5,371.2 " +
    "L 385.8,372.6 L 385.8,373.5 L 384,378.6 L 384,379.8 " +
    "L 384.4,381 L 386.2,383.7 L 390.3,388.8 L 406.9,412.2 " +
    "L 406.9,413.6 L 405.1,418.1 L 404.2,419.4 L 403.8,421 " +
    "L 402.4,423.3 L 400.9,427.1 L 399.1,430.5 L 398.4,432.5 " +
    "L 397.5,433.8 L 397,435.4 L 394.6,440.4 L 393.4,443.3 " +
    "L 392.3,445.1 L 392.1,446.2 L 391.2,447.6 L 388.3,454.3 " +
    "L 387.8,454.8 L 387.8,455.2 L 386.7,457.3 L 386.7,458.6 " +
    "L 389.2,463.8 L 389.2,466.3 L 389.4,466.5 L 387.6,473.9 " +
    "L 387.6,475.3 L 389.2,477.7 L 395.7,485.2 L 396.1,486.1 " +
    "L 401.3,492.7 L 402,493.8 L 402,494.7 L 399.1,499.6 " +
    "L 399.1,500.1 L 397.9,501.4 L 397.3,502.8 L 396.1,503.8 " +
    "L 385.1,510.2 L 381,513.4 L 380.8,514.3 L 381.5,516.3 " +
    "L 384,521.5 L 384.9,524.4 L 382.8,527.1 L 375.6,534.7 " +
    "L 372.7,538.6 L 372.7,539.3 L 373.4,540.8 L 373.8,541.3 " +
    "L 378.3,550.5 L 378.3,552.5 L 376.3,561.1 L 376.3,562.2 " +
    "L 375.9,563.3 L 376.1,564.9 L 378.6,566.7 L 380.1,567.5 " +
    "L 380.8,568.1 L 386.2,571.1 L 387.1,572 L 398.4,589.1 " +
    "L 398.4,590 L 397,592.1 L 389.6,602.6 L 388.5,604.6 " +
    "L 387.1,606.2 L 387.1,606.5 L 386,607.7 L 379.7,617.4 " +
    "L 377.2,620.6 L 376.1,622.6 L 375.4,623.3 L 374.7,624.8 " +
    "L 376.1,632.5 L 377.2,634.7 L 377.7,636.3 L 378.3,637.2 " +
    "L 378.6,638.4 L 380.4,641.7 L 380.8,643.5 L 381.7,644.9 " +
    "L 382.4,646.5 L 382.4,647.1 L 383.5,649.2 L 383.7,650.3 " +
    "L 387.6,658.6 L 387.8,659.7 L 388.5,660.6 L 389.4,663.6 " +
    "L 390.3,665.1 L 390.3,665.8 L 388.5,669 L 388.3,670.2 " +
    "L 385.5,675.6 L 385.5,675.9 L 380.1,686.4 L 380.1,686.7 " +
    "L 377.9,690.6 L 375.9,695.4 L 375.9,696.6 L 378.1,702.8 " +
    "L 378.6,704.7 L 379.2,705.9 L 379.7,707.5 L 380.1,708 " +
    "L 380.6,710 L 381.3,711.1 L 381.3,711.8 L 382.2,713.4 " +
    "L 382.4,714.7 L 383.1,715.8 L 383.1,716.5 L 384.6,720.3 " +
    "L 385.3,722.8 L 386,723.9 L 386.2,725.3 L 387.1,727.1 " +
    "L 387.4,728.4 L 388,729.3 L 388.3,730.7 L 388.7,731.4 " +
    "L 388.7,900 L 800,900 L 800,150 L 375.2,150 " +
    "Z "

/** Colours of one star, taken from the theme the same way the app icon takes them. */
@Immutable
class StarColors(val outer: Color, val inner: Color, val emptyOuter: Color, val emptyInner: Color)

/**
 * The icon's own two accent shades (its deep cube side and its pale cube top) with the hue and
 * saturation of the theme's primary, so stars follow light/dark, dynamic colour and the custom seed
 * exactly like the logo does. In dark mode the pair is swapped for lighter shades to stay readable.
 */
@Composable
fun rememberStarColors(): StarColors {
    val scheme = MaterialTheme.colorScheme
    val primary = scheme.primary
    val dark = scheme.surface.luminance() < 0.5f
    val onSurface = scheme.onSurface
    val surface = scheme.surface
    return remember(primary, dark, onSurface, surface) {
        StarColors(
            outer = (if (dark) Color(0xFFB586FB) else Color(0xFF5325C1)).inHueOf(primary),
            inner = (if (dark) Color(0xFF7636F6) else Color(0xFFB586FB)).inHueOf(primary),
            emptyOuter = onSurface.copy(alpha = 0.15f),
            emptyInner = surface.copy(alpha = 0.6f),
        )
    }
}

/** The accent used wherever a rating needs one flat colour (icons, ranks). */
@Composable
fun starAccent(): Color = rememberStarColors().outer

/** Hue and saturation of [primary], this colour's own lightness. Same rule as the app icon. */
private fun Color.inHueOf(primary: Color): Color {
    val max = maxOf(primary.red, primary.green, primary.blue)
    val min = minOf(primary.red, primary.green, primary.blue)
    val delta = max - min
    val lightness = (max + min) / 2f
    val saturation = if (delta == 0f) 0f else (delta / (1f - abs(2f * lightness - 1f))).coerceIn(0f, 1f)
    val hue = if (delta == 0f) 0f else when (max) {
        primary.red -> ((primary.green - primary.blue) / delta) % 6f
        primary.green -> (primary.blue - primary.red) / delta + 2f
        else -> (primary.red - primary.green) / delta + 4f
    } * 60f
    val own = (maxOf(red, green, blue) + minOf(red, green, blue)) / 2f
    return Color.hsl((hue + 360f) % 360f, saturation, own)
}

private fun path(d: String) = PathParser().parsePathString(d).toPath()

private class StarPaths {
    val fullOuter = path(FULL_OUTER)
    val fullInner = path(FULL_INNER)
    val leftOuter = path(LEFT_OUTER)
    val leftInner = path(LEFT_INNER)
    val edge = path(BREAK_EDGE)
    private val region = path(RIGHT_REGION)
    val rightOuter = Path.combine(PathOperation.Intersect, fullOuter, region)
    val rightInner = Path.combine(PathOperation.Intersect, fullInner, region)
}

// Built once for the whole app: combining the paths is expensive and lists show many stars.
private val sharedPaths by lazy { StarPaths() }

/** Number of half stars (0..10) for a rating in stars (0..5). */
fun halfStarsOf(stars: Float): Int = (stars * 2f).roundToInt().coerceIn(0, 10)

/** "4" or "4,5": a rating in half stars as text. */
fun formatStars(halfStars: Int): String =
    if (halfStars % 2 == 0) "${halfStars / 2}" else String.format(Locale.getDefault(), "%.1f", halfStars / 2f)

/**
 * Five stars. [rating] is 0, 0.5, 1 ... 5. With [onRatingChange] the stars can be tapped: a tap sets
 * the star, a second tap on the same full star breaks it to a half, a third heals it again.
 * Without it they are read-only (and do not animate, so lists stay calm).
 */
@Composable
fun StarRating(
    rating: Float,
    modifier: Modifier = Modifier,
    onRatingChange: ((Float) -> Unit)? = null,
    starWidth: Dp = 56.dp,
    spacing: Dp = 8.dp,
    animate: Boolean = true,
) {
    val paths = sharedPaths
    val colors = rememberStarColors()
    val half = halfStarsOf(rating)
    val value = half / 2f
    val description = stringResource(R.string.rating_stars_desc, formatStars(half))
    Row(
        modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        for (i in 1..5) {
            AnimatedStar(
                paths = paths,
                colors = colors,
                filled = value >= i - 0.5f,
                broken = value == i - 0.5f,
                animate = animate && onRatingChange != null,
                modifier = Modifier
                    .width(starWidth)
                    .then(
                        if (onRatingChange == null) Modifier else Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onRatingChange(if (value == i.toFloat()) i - 0.5f else i.toFloat()) },
                    ),
            )
        }
    }
}

@Composable
private fun AnimatedStar(paths: StarPaths, colors: StarColors, filled: Boolean, broken: Boolean, animate: Boolean, modifier: Modifier) {
    val pop = remember { Animatable(1f) }
    val crack = remember { Animatable(if (broken) 1f else 0f) }
    var first by remember { mutableStateOf(true) }

    LaunchedEffect(filled, animate) {
        val initial = first
        first = false
        if (filled && animate && !initial) {
            pop.snapTo(0.6f)
            pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 400f))
        } else {
            pop.snapTo(1f)
        }
    }
    LaunchedEffect(broken, animate) {
        val target = if (broken) 1f else 0f
        if (animate) crack.animateTo(target, tween(if (broken) 800 else 300)) else crack.snapTo(target)
    }

    Canvas(modifier.aspectRatio(579f / 561f)) {
        val s = size.width / 579f
        scale(s * pop.value, s * pop.value, pivot = Offset.Zero) {
            // Pop from the middle
            val shift = 1f / pop.value - 1f
            translate(289.5f * shift - 86f, 280.5f * shift - 237f) {
                drawStar(paths, colors, filled, crack.value)
            }
        }
    }
}

private fun DrawScope.drawStar(p: StarPaths, c: StarColors, filled: Boolean, t: Float) {
    if (!filled) {
        drawPath(p.fullOuter, c.emptyOuter)
        drawPath(p.fullInner, c.emptyInner)
        return
    }
    // Phase 1 (to 0.3): wobble. Phase 2: the right half falls off.
    if (t < 0.3f) {
        val wobble = kotlin.math.sin(t / 0.3f * 6f * Math.PI.toFloat()) * 7f
        rotate(wobble, pivot = Offset(375.5f, 517f)) {
            drawPath(p.fullOuter, c.outer)
            drawPath(p.fullInner, c.inner)
            if (t > 0.1f) drawPath(p.edge, c.outer, style = Stroke(8f))
        }
        return
    }
    val f = (t - 0.3f) / 0.7f
    drawPath(p.leftOuter, c.outer)
    drawPath(p.leftInner, c.inner)
    if (f >= 1f) return

    val alpha = 1f - f * f
    translate(130f * f, -60f * f + 360f * f * f) {
        rotate(55f * f, pivot = Offset(500f, 520f)) {
            drawPath(p.rightOuter, c.outer, alpha)
            drawPath(p.rightInner, c.inner, alpha)
            clipPath(p.rightOuter) { drawPath(p.edge, c.outer, alpha, Stroke(24f)) }
        }
    }
    // Shards
    listOf(Offset(150f, -170f), Offset(230f, 20f), Offset(90f, 210f)).forEachIndexed { n, v ->
        val o = Offset(410f, 370f + n * 140f) + v * f
        val shard = Path().apply {
            moveTo(o.x, o.y - 18f); lineTo(o.x + 16f, o.y + 10f); lineTo(o.x - 12f, o.y + 14f); close()
        }
        drawPath(shard, c.outer, alpha)
    }
}

/** One small, static star (full, or half with the right side gone) for badges and chips. */
@Composable
fun StarGlyph(modifier: Modifier = Modifier, size: Dp = 14.dp, half: Boolean = false) {
    val colors = rememberStarColors()
    val paths = sharedPaths
    Canvas(modifier.width(size).aspectRatio(579f / 561f)) {
        val s = this.size.width / 579f
        scale(s, s, pivot = Offset.Zero) {
            translate(-86f, -237f) {
                drawPath(if (half) paths.leftOuter else paths.fullOuter, colors.outer)
                drawPath(if (half) paths.leftInner else paths.fullInner, colors.inner)
            }
        }
    }
}

/**
 * The star as a tintable icon (outline ring), for places that take an ImageVector, such as the
 * "Bewertungen" card. The tint comes from the caller; use [starAccent] to follow the theme.
 */
val StarOutlineIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "RatingStar",
        defaultWidth = 24.dp,
        defaultHeight = (24f * 561f / 579f).dp,
        viewportWidth = 579f,
        viewportHeight = 561f,
    ).addGroup(translationX = -86f, translationY = -237f)
        .addPath(
            pathData = PathParser().parsePathString(FULL_OUTER + FULL_INNER).toNodes(),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black),
        )
        .clearGroup()
        .build()
}

@Preview(showBackground = true)
@Composable
private fun StarRatingPreview() {
    var rating by remember { mutableStateOf(3f) }
    StarRating(rating, onRatingChange = { rating = it }, starWidth = 56.dp)
}
