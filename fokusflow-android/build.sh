#!/bin/bash
# FokusFlow Android App - Build & Deploy Script

set -e  # Exit on error

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
GRADLE_WRAPPER="$PROJECT_ROOT/gradlew"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Functions
print_header() {
    echo -e "${GREEN}=== $1 ===${NC}"
}

print_error() {
    echo -e "${RED}✗ $1${NC}"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

print_warning() {
    echo -e "${YELLOW}! $1${NC}"
}

# Check requirements
check_requirements() {
    print_header "Checking Requirements"
    
    if ! command -v java &> /dev/null; then
        print_error "Java is not installed"
        exit 1
    fi
    print_success "Java found: $(java -version 2>&1 | head -1)"
    
    if ! command -v adb &> /dev/null; then
        print_warning "ADB not found - install Android SDK"
    else
        print_success "ADB found"
    fi
}

# Build debug APK
build_debug() {
    print_header "Building Debug APK"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" clean assembleDebug
    print_success "Debug APK built successfully"
    echo "Location: $PROJECT_ROOT/app/build/outputs/apk/debug/app-debug.apk"
}

# Build release APK
build_release() {
    print_header "Building Release APK"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" clean assembleRelease
    print_success "Release APK built successfully"
    echo "Location: $PROJECT_ROOT/app/build/outputs/apk/release/app-release.apk"
}

# Install on device
install_debug() {
    print_header "Installing Debug APK on Device"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" installDebug
    print_success "App installed successfully"
}

# Run tests
run_tests() {
    print_header "Running Tests"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" test
    print_success "Tests completed"
}

# Run connected tests
run_android_tests() {
    print_header "Running Android Instrumented Tests"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" connectedAndroidTest
    print_success "Android tests completed"
}

# Lint check
lint_check() {
    print_header "Running Lint Checks"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" lint
    print_success "Lint check completed"
}

# Clean build
clean_build() {
    print_header "Cleaning Build Files"
    cd "$PROJECT_ROOT"
    "$GRADLE_WRAPPER" clean
    print_success "Build cleaned"
}

# Check build config
check_config() {
    print_header "Checking Configuration"
    
    if [ ! -f "$PROJECT_ROOT/app/google-services.json" ]; then
        print_error "google-services.json not found!"
        print_warning "Download from Firebase Console and place in: $PROJECT_ROOT/app/"
        exit 1
    fi
    print_success "google-services.json found"
    
    # Check BASE_URL in modules.kt
    if grep -q "http://localhost:8080" "$PROJECT_ROOT/app/src/main/kotlin/com/fokusflow/app/di/modules.kt"; then
        print_warning "BASE_URL is still set to localhost"
        print_warning "Update in modules.kt before production"
    fi
    print_success "Configuration check passed"
}

# Show help
show_help() {
    cat << EOF
FokusFlow Android App - Build Script

Usage: ./build.sh [command]

Commands:
    debug           Build debug APK
    release         Build release APK
    install         Build & install debug APK on device
    test            Run unit tests
    android-test    Run instrumented tests on device
    lint            Run lint checks
    clean           Clean build files
    check-config    Verify configuration
    help            Show this help message

Examples:
    ./build.sh debug                # Build debug APK
    ./build.sh install              # Build & install on device
    ./build.sh test                 # Run tests
    ./build.sh check-config         # Verify setup

EOF
}

# Main script
case "${1:-help}" in
    debug)
        check_requirements
        check_config
        build_debug
        ;;
    release)
        check_requirements
        check_config
        build_release
        ;;
    install)
        check_requirements
        check_config
        install_debug
        ;;
    test)
        check_requirements
        run_tests
        ;;
    android-test)
        check_requirements
        run_android_tests
        ;;
    lint)
        check_requirements
        lint_check
        ;;
    clean)
        clean_build
        ;;
    check-config)
        check_config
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
