#!/bin/bash
# FokusFlow Capacitor Android Build Script

set -e  # Exit on error

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$PROJECT_DIR/android"

# Colors
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m'

print_header() {
    echo -e "${GREEN}=== $1 ===${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}! $1${NC}"
}

# Check prerequisites
check_requirements() {
    print_header "Checking Prerequisites"
    
    if ! command -v node &> /dev/null; then
        print_error "Node.js is not installed"
        exit 1
    fi
    print_success "Node.js found: $(node --version)"
    
    if ! command -v npm &> /dev/null; then
        print_error "npm is not installed"
        exit 1
    fi
    print_success "npm found: $(npm --version)"
    
    if ! command -v ng &> /dev/null; then
        print_warning "Angular CLI not found (trying npx)"
    fi
    
    if ! command -v adb &> /dev/null; then
        print_warning "ADB not found - cannot install APK"
    else
        print_success "ADB found"
    fi
}

# Build Angular app
build_angular() {
    print_header "Building Angular App for Production"
    cd "$PROJECT_DIR"
    
    ng build --configuration production
    print_success "Angular build complete"
}

# Copy web assets to Android
copy_assets() {
    print_header "Copying Web Assets to Android"
    cd "$PROJECT_DIR"
    
    npx cap copy android
    print_success "Web assets copied"
}

# Sync Capacitor
sync_capacitor() {
    print_header "Syncing Capacitor"
    cd "$PROJECT_DIR"
    
    npx cap sync android
    print_success "Capacitor synced"
}

# Build Android APK
build_android() {
    print_header "Building Android APK"
    cd "$ANDROID_DIR"
    
    if [ "$1" == "release" ]; then
        print_header "Building Release APK"
        ./gradlew assembleRelease
        print_success "Release APK built"
        echo "Location: $ANDROID_DIR/app/build/outputs/apk/release/"
    else
        ./gradlew assembleDebug
        print_success "Debug APK built"
        echo "Location: $ANDROID_DIR/app/build/outputs/apk/debug/app-debug.apk"
    fi
}

# Install on device
install_apk() {
    print_header "Installing APK on Device"
    
    APK="$ANDROID_DIR/app/build/outputs/apk/debug/app-debug.apk"
    
    if [ ! -f "$APK" ]; then
        print_error "APK not found at $APK"
        echo "Build APK first with: $0 build"
        exit 1
    fi
    
    adb install -r "$APK"
    print_success "APK installed"
}

# Run app
run_app() {
    print_header "Starting App"
    
    adb shell am start -n com.fokusflow.app/.MainActivity
    print_success "App started"
}

# Open in Android Studio
open_studio() {
    print_header "Opening Android Studio"
    
    if command -v studio &> /dev/null; then
        studio "$ANDROID_DIR" &
    else
        print_warning "Android Studio not found in PATH"
        echo "Manually open: $ANDROID_DIR"
    fi
}

# Show help
show_help() {
    cat << EOF
FokusFlow Capacitor Android Build Script

Usage: ./build-android.sh [command]

Commands:
    init            Initialize Capacitor (first time only)
    build           Build Angular + Android APK
    build-angular   Build Angular only
    copy-assets     Copy web assets to Android
    build-apk       Build APK only (after build-angular)
    install         Install APK on device
    run             Install and run app on device
    release         Build release APK (requires signing)
    studio          Open in Android Studio
    help            Show this help message

Examples:
    ./build-android.sh build           # Full build
    ./build-android.sh run             # Build, install & run
    ./build-android.sh build-apk       # APK only (faster)

EOF
}

# Initialize Capacitor
init_capacitor() {
    print_header "Initializing Capacitor"
    cd "$PROJECT_DIR"
    
    if [ -f "capacitor.config.ts" ]; then
        print_warning "Capacitor already initialized"
        return
    fi
    
    npx cap init FokusFlow com.fokusflow.app
    npx cap add android
    print_success "Capacitor initialized"
}

# Main
case "${1:-help}" in
    init)
        check_requirements
        init_capacitor
        ;;
    build)
        check_requirements
        build_angular
        copy_assets
        build_android
        ;;
    build-angular)
        check_requirements
        build_angular
        copy_assets
        ;;
    copy-assets)
        copy_assets
        ;;
    build-apk)
        build_android
        ;;
    install)
        install_apk
        ;;
    run)
        check_requirements
        build_angular
        copy_assets
        build_android
        install_apk
        run_app
        ;;
    release)
        check_requirements
        build_angular
        copy_assets
        build_android release
        ;;
    studio)
        open_studio
        ;;
    help|--help|-h)
        show_help
        ;;
    *)
        print_error "Unknown command: $1"
        show_help
        exit 1
        ;;
esac

print_success "Done!"
