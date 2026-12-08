import UIKit
import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let controller = MainViewControllerKt.mainViewController()
        let reporter = SystemVerticalBarReporter(frame: controller.view.bounds)
        reporter.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        reporter.isUserInteractionEnabled = false
        controller.view.addSubview(reporter)
        return controller
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
                .ignoresSafeArea(.keyboard) // Compose has own keyboard handler
    }
}

/// Tells the shared code about the system's vertical status bar (`SystemVerticalBar` in Kotlin).
/// On iPhone Duo the system stacks the camera, clock and signal down one side of the screen, in
/// both postures, and sets that band aside as a horizontal safe area inset. The navigation rail
/// moves into it. This is read here because the UIKit that Kotlin binds predates `verticalBarEdge`
/// and `reservedRegions`.
///
/// A clear view over the whole Compose view that takes no touches. Everything is read in
/// `layoutSubviews`, where UIKit tracks the traits that were read and lays out again when the bar
/// changes edge.
final class SystemVerticalBarReporter: UIView {
    private struct Report: Equatable {
        var edge: String?
        var width: CGFloat = 0
        var topClearance: CGFloat?
        var column: ColumnMargins?
    }

    private struct ColumnMargins: Equatable {
        let outer: CGFloat
        let inner: CGFloat
    }

    private var lastReport: Report?

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard #available(iOS 27.1, *) else { return }
        var report = Report()
        switch traitCollection.verticalBarEdge {
        case .leading: report.edge = "leading"
        case .trailing: report.edge = "trailing"
        default: break
        }
        if let edge = report.edge {
            // The trait follows layout direction; safeAreaInsets are physical.
            let onRight = (edge == "trailing") == (effectiveUserInterfaceLayoutDirection == .leftToRight)
            report.width = onRight ? safeAreaInsets.right : safeAreaInsets.left
            report.topClearance = indicatorsBottom(onRight: onRight, width: report.width)
            report.column = columnMargins(onRight: onRight, width: report.width)
        }
        guard report != lastReport else { return }
        lastReport = report
        MainViewControllerKt.updateSystemVerticalBar(
            edge: report.edge,
            width: Double(report.width),
            topClearance: report.topClearance.map { KotlinDouble(value: Double($0)) },
            columnOuterMargin: report.column.map { KotlinDouble(value: Double($0.outer)) },
            columnInnerMargin: report.column.map { KotlinDouble(value: Double($0.inner)) }
        )
    }

    /// How far down the band the system's indicators reach: the lowest active occlusion in its
    /// upper half. An occlusion that runs on below that half counts only as far as the half, so
    /// the rail always keeps the lower half of the band.
    @available(iOS 27.1, *)
    private func indicatorsBottom(onRight: Bool, width: CGFloat) -> CGFloat? {
        guard width > 0 else { return nil }
        let band = CGRect(x: onRight ? bounds.width - width : 0, y: 0, width: width, height: bounds.height / 2)
        return reservedRegions(kind: .occlusion)
            .filter { $0.isActive && $0.frame.intersects(band) }
            .map { min($0.frame.maxY, band.maxY) }
            .max()
    }

    /// What the system leaves on each side of its indicators inside the band. They are not centred
    /// in it. The bar layout region is new in iOS 27.2; on 27.1 the rail centres in the band.
    private func columnMargins(onRight: Bool, width: CGFloat) -> ColumnMargins? {
        guard #available(iOS 27.2, *), width > 0 else { return nil }
        let insets = edgeInsets(for: .bar(onEdge: onRight ? UIRectEdge.right : UIRectEdge.left))
        return onRight
            ? ColumnMargins(outer: insets.right, inner: insets.left - (bounds.width - width))
            : ColumnMargins(outer: insets.left, inner: insets.right - (bounds.width - width))
    }
}
