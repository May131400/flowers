// order-detail.js订单详情页面JavaScript
// 订单详情页面JavaScript
// 订单详情页面JavaScript

// ==================== 页面初始化 ====================
document.addEventListener('DOMContentLoaded', function () {
    console.log('页面加载完成，初始化功能...');

    // 移除所有状态检查逻辑，只保留基本功能
    initStarRating();
    initCharCounters();
    setupEventListeners();
    // 安全的调试
    safeDebug();

    // 为确认收货按钮绑定事件（如果使用事件委托可以跳过）
    setupConfirmReceiptButton();

    console.log('页面初始化完成');
});

// ==================== 初始化函数 ====================

function initStarRating() {
    console.log('初始化星星评分...');

    document.querySelectorAll('.star-rating').forEach(ratingContainer => {
        const inputs = ratingContainer.querySelectorAll('input[type="radio"]');
        const ratingText = document.getElementById(ratingContainer.id.replace('starRating', 'ratingText'));

        inputs.forEach(input => {
            input.addEventListener('change', function () {
                const rating = this.value;
                if (ratingText) {
                    ratingText.textContent = `${rating}星评价`;
                    ratingText.className = 'rating-text small text-warning fw-bold mt-1';
                }

                // 更新星星颜色
                const labels = ratingContainer.querySelectorAll('label');
                labels.forEach(label => {
                    const labelInput = ratingContainer.querySelector(`input[value="${label.nextElementSibling?.value || label.previousElementSibling?.value}"]`);
                    if (labelInput && parseInt(labelInput.value) <= parseInt(rating)) {
                        label.style.color = '#f59e0b';
                    } else {
                        label.style.color = '#d1d5db';
                    }
                });
            });

            // 添加悬停效果
            input.addEventListener('mouseenter', function () {
                const hoverRating = this.value;
                const labels = ratingContainer.querySelectorAll('label');
                labels.forEach(label => {
                    const labelInput = ratingContainer.querySelector(`input[value="${label.nextElementSibling?.value || label.previousElementSibling?.value}"]`);
                    if (labelInput && parseInt(labelInput.value) <= parseInt(hoverRating)) {
                        label.style.color = '#fbbf24';
                    }
                });
            });

            input.addEventListener('mouseleave', function () {
                const checkedInput = ratingContainer.querySelector('input[type="radio"]:checked');
                const labels = ratingContainer.querySelectorAll('label');

                labels.forEach(label => {
                    if (checkedInput) {
                        const labelInput = ratingContainer.querySelector(`input[value="${label.nextElementSibling?.value || label.previousElementSibling?.value}"]`);
                        if (labelInput && parseInt(labelInput.value) <= parseInt(checkedInput.value)) {
                            label.style.color = '#f59e0b';
                        } else {
                            label.style.color = '#d1d5db';
                        }
                    } else {
                        label.style.color = '#d1d5db';
                    }
                });
            });
        });
    });
}

function initCharCounters() {
    console.log('初始化字符计数器...');

    document.querySelectorAll('.review-content-textarea').forEach(textarea => {
        updateCharCounter(textarea);

        textarea.addEventListener('input', function () {
            updateCharCounter(this);
        });
    });
}

function setupEventListeners() {
    console.log('设置事件监听器...');

    // 配送时间段选择事件
    const deliveryTimeRange = document.getElementById('deliveryTimeRange');
    if (deliveryTimeRange) {
        deliveryTimeRange.addEventListener('change', function () {
            const customTimeContainer = document.getElementById('customTimeContainer');
            if (this.value === 'custom') {
                customTimeContainer.style.display = 'block';
            } else {
                customTimeContainer.style.display = 'none';
            }
        });
    }

    // 表单提交验证
    const reviewForm = document.getElementById('reviewModalForm');
    if (reviewForm) {
        reviewForm.addEventListener('submit', function (e) {
            return validateReviewForm(e);
        });
    }

    // 设置拖拽上传
    setupDragAndDrop();
}

// ==================== 订单操作函数 ====================

// 支付订单
function payOrder(orderId) {
    if (confirm('确定要支付这个订单吗？')) {
        window.location.href = '/order/checkout?orderId=' + orderId + '&type=existing';
    }
}

// 取消订单
function cancelOrder(orderId) {
    console.log('取消订单，订单ID:', orderId);
    if (confirm('确定要取消这个订单吗？')) {
        fetch('/order/cancel', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'X-Requested-With': 'XMLHttpRequest'
            },
            body: JSON.stringify({orderId: orderId})
        })
            .then(response => response.json())
            .then(data => {
                if (data.success) {
                    showSuccessMessage(data.message || '订单取消成功');
                    setTimeout(() => {
                        location.reload();
                    }, 2000);
                } else {
                    showErrorMessage(data.message || '取消失败');
                }
            })
            .catch(error => {
                console.error('Error:', error);
                showErrorMessage('取消订单失败，请稍后重试');
            });
    }
}

// 再来一单
function reorder(orderId) {
    console.log('再来一单函数被调用，订单ID:', orderId, typeof orderId);

    // 验证orderId
    if (!orderId || orderId === 'null' || orderId === 'undefined') {
        console.error('无效的订单ID:', orderId);
        alert('订单信息无效，请刷新页面后重试');
        return;
    }

    // 转换为数字
    orderId = parseInt(orderId);
    if (isNaN(orderId) || orderId <= 0) {
        console.error('订单ID不是有效数字:', orderId);
        alert('订单信息格式错误');
        return;
    }

    // 确认对话框
    const userConfirmed = confirm('确定要再次购买这个订单的商品吗？\n\n商品将添加到您的购物车中。');
    if (!userConfirmed) {
        console.log('用户取消操作');
        return;
    }

    console.log('开始处理再来一单，订单ID:', orderId);

    // 获取当前按钮
    const button = event?.target || document.querySelector(`[data-order-id="${orderId}"]`);
    let originalHTML = '';

    // 显示加载状态
    if (button) {
        originalHTML = button.innerHTML;
        button.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>处理中...';
        button.disabled = true;
        console.log('按钮状态已更新为加载中');
    }

    // 构建URL
    const url = `/order/reorder/${orderId}`;
    console.log('请求URL:', url);

    // 发送请求
    fetch(url, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'X-Requested-With': 'XMLHttpRequest'
        },
        credentials: 'include' // 包含cookies
    })
        .then(response => {
            console.log('响应状态:', response.status, response.statusText);

            // 恢复按钮状态
            if (button) {
                button.innerHTML = originalHTML;
                button.disabled = false;
            }

            if (!response.ok) {
                // 尝试解析错误消息
                return response.text().then(text => {
                    console.error('错误响应:', text);
                    throw new Error(`请求失败 (${response.status}): ${text || '未知错误'}`);
                });
            }
            return response.json();
        })
        .then(data => {
            console.log('响应数据:', data);

            if (data.success) {
                // 显示成功消息
                const message = data.message || '商品已成功添加到购物车！';
                alert(message);

                // 可选：显示购物车数量
                if (data.cartItemCount !== undefined) {
                    updateCartCount(data.cartItemCount);
                }

                // 跳转到购物车页面
                setTimeout(() => {
                    console.log('跳转到购物车页面');
                    window.location.href = '/cart';
                }, 1000);

            } else {
                // 显示错误消息
                const errorMsg = data.message || '操作失败，请稍后重试';
                alert(errorMsg);

                // 如果需要登录，跳转到登录页面
                if (data.redirect) {
                    setTimeout(() => {
                        window.location.href = data.redirect;
                    }, 1500);
                }
            }
        })
        .catch(error => {
            console.error('再来一单请求失败:', error);

            // 恢复按钮状态
            if (button) {
                button.innerHTML = originalHTML;
                button.disabled = false;
            }

            // 显示错误消息
            alert('操作失败: ' + error.message);

            // 备用方案：使用表单提交
            console.log('尝试备用方案...');
            fallbackReorder(orderId);
        });
}

// 更新购物车数量
function updateCartCount(count) {
    const cartCountElement = document.getElementById('cartCount') ||
        document.querySelector('.cart-count');
    if (cartCountElement) {
        cartCountElement.textContent = count;
        cartCountElement.style.display = 'inline-block';
        console.log('购物车数量已更新为:', count);
    }
}

// 联系客服
function contactService() {
    alert('正在为您连接客服...');
}

// 滚动到评价区域
function scrollToReviews() {
    const reviewSection = document.querySelector('.review-display-section');
    if (reviewSection) {
        reviewSection.scrollIntoView({behavior: 'smooth', block: 'start'});
        reviewSection.style.animation = 'highlight 2s';

        // 添加临时高亮样式
        const style = document.createElement('style');
        style.textContent = `
            @keyframes highlight {
                0% { background-color: transparent; }
                50% { background-color: rgba(245, 158, 11, 0.1); }
                100% { background-color: transparent; }
            }
        `;
        document.head.appendChild(style);

        setTimeout(() => {
            style.remove();
        }, 2000);
    }
}

// ==================== 确认收货功能 ====================

function checkConfirmReceiptButton() {
    console.log('=== 检查确认收货按钮（简化版） ===');

    const confirmReceiptBtn = document.querySelector('.confirm-receipt-btn');
    if (confirmReceiptBtn) {
        const orderId = confirmReceiptBtn.dataset.orderId;
        console.log('✅ 找到确认收货按钮，订单ID:', orderId);

        // ★★★★★ 修复：完全不检查状态，只做日志记录 ★★★★★
        const orderStatusElement = document.querySelector('.status-badge');
        const currentStatus = orderStatusElement ? orderStatusElement.textContent.trim() : '';

        console.log('订单状态:', currentStatus);
        console.log('按钮可见性:', confirmReceiptBtn.offsetParent !== null);

        // 不进行任何隐藏操作，完全信任Thymeleaf的条件渲染
        // 只在控制台输出信息用于调试

        // 添加调试信息但不影响显示
        const debugDiv = document.createElement('div');
        debugDiv.className = 'alert alert-info mt-2';
        debugDiv.innerHTML = `
            <small>
                <i class="fas fa-info-circle"></i> 
                订单状态: "${currentStatus}"<br>
                按钮显示状态: 已显示<br>
                处理时间: ${new Date().toLocaleTimeString()}
            </small>
        `;

        // 可选：添加调试信息
        const buttonContainer = confirmReceiptBtn.closest('.action-button-item');
        if (buttonContainer) {
            buttonContainer.appendChild(debugDiv);
        }
    } else {
        console.log('⚠️ 未找到确认收货按钮');

        // 输出调试信息
        const showReceipt = document.getElementById('debugShowReceipt');
        if (showReceipt) {
            console.log('服务器显示按钮:', showReceipt.textContent);
        }
    }
}

// 确认收货
function confirmReceipt(orderId) {
    console.log('确认收货函数被调用，订单ID:', orderId);

    // 验证orderId
    if (!orderId || isNaN(orderId) || orderId <= 0) {
        console.error('订单ID无效:', orderId);
        showErrorMessage('订单ID无效');
        return;
    }

    // 显示确认对话框
    const confirmed = confirm('确定已经收到商品了吗？\n\n确认收货后：\n1. 订单状态将变为"已收货"\n2. 可以开始评价商品\n3. 交易即将完成');

    if (!confirmed) {
        console.log('用户取消操作');
        return;
    }

    // 显示加载状态
    const confirmBtn = document.querySelector(`#confirmReceiptBtn, .confirm-receipt-btn[data-order-id="${orderId}"]`);
    if (confirmBtn) {
        confirmBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>处理中...';
        confirmBtn.disabled = true;
    }

    // 发送请求 - 后端会验证状态
    fetch('/order/complete', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'X-Requested-With': 'XMLHttpRequest'
        },
        body: JSON.stringify({orderId: orderId})
    })
        .then(response => {
            if (!response.ok) {
                return response.json().then(data => {
                    throw new Error(data.message || '请求失败');
                }).catch(() => {
                    throw new Error('网络响应异常');
                });
            }
            return response.json();
        })
        .then(data => {
            console.log('响应数据:', data);

            // 恢复按钮状态
            if (confirmBtn) {
                confirmBtn.innerHTML = '<i class="fas fa-check me-2"></i>确认收货';
                confirmBtn.disabled = false;
            }

            if (data.success) {
                showSuccessMessage(data.message || '确认收货成功！');

                // 更新页面状态显示
                const statusElement = document.querySelector('.status-已发货, .status-badge');
                if (statusElement) {
                    statusElement.textContent = '已收货';
                    statusElement.className = 'status-已收货';
                }

                // 隐藏确认收货按钮
                if (confirmBtn && confirmBtn.parentElement) {
                    confirmBtn.parentElement.style.display = 'none';
                }

                // 刷新页面以获取最新状态
                setTimeout(() => {
                    location.reload();
                }, 2000);
            } else {
                showErrorMessage(data.message || '确认收货失败');
            }
        })
        .catch(error => {
            console.error('确认收货请求失败:', error);

            // 恢复按钮状态
            if (confirmBtn) {
                confirmBtn.innerHTML = '<i class="fas fa-check me-2"></i>确认收货';
                confirmBtn.disabled = false;
            }

            showErrorMessage('操作失败: ' + error.message);
        });
}

// 更新订单状态显示
function updateOrderStatus(newStatus) {
    // 更新状态徽章
    const statusBadge = document.querySelector('.status-badge');
    const inlineStatus = document.querySelector('.inline-status');

    if (statusBadge) {
        statusBadge.textContent = newStatus;
        statusBadge.className = 'status-badge';
        statusBadge.classList.add('status-' + newStatus);
    }

    if (inlineStatus) {
        inlineStatus.textContent = newStatus;
    }

    console.log('订单状态更新为:', newStatus);
}

// ==================== 评价功能 ====================

// 打开评价模态框
function openReviewModal() {
    console.log('打开评价模态框...');

    // 获取评价模态框
    const reviewModalElement = document.getElementById('reviewModal');
    if (!reviewModalElement) {
        console.error('未找到评价模态框元素');
        return;
    }

    // 重置所有评分
    document.querySelectorAll('.star-rating input[type="radio"]').forEach(radio => {
        radio.checked = false;
    });

    // 重置评分文本
    document.querySelectorAll('.rating-text').forEach(text => {
        text.textContent = '请选择评分';
        text.className = 'rating-text small text-muted mt-1';
    });

    // 重置星星颜色
    document.querySelectorAll('.star-rating label').forEach(label => {
        label.style.color = '#d1d5db';
    });

    // 清空所有文本区域
    document.querySelectorAll('.review-content-textarea').forEach(textarea => {
        textarea.value = '';
        updateCharCounter(textarea);
    });

    // 清空图片上传
    const imageUpload = document.getElementById('reviewImageUpload');
    if (imageUpload) imageUpload.value = '';

    // 清空图片预览
    const previewContainer = document.getElementById('imagePreviewContainer');
    const preview = document.getElementById('imagePreview');
    if (preview) preview.innerHTML = '';
    if (previewContainer) previewContainer.style.display = 'none';

    // 重置计数
    const countSpan = document.getElementById('selectedCount');
    if (countSpan) countSpan.textContent = '0';

    // 初始化星星评分
    initStarRating();

    // 显示模态框
    const reviewModal = new bootstrap.Modal(reviewModalElement);
    reviewModal.show();

    console.log('评价模态框已打开');
}

// 更新字符计数器
function updateCharCounter(textarea) {
    const counter = textarea.nextElementSibling?.querySelector('.char-count');
    if (counter) {
        const length = textarea.value.length;
        counter.textContent = length;

        // 更新父元素的颜色
        const counterParent = counter.parentElement;
        if (length > 450) {
            counterParent.style.color = '#dc3545';
        } else if (length > 400) {
            counterParent.style.color = '#ffc107';
        } else {
            counterParent.style.color = '#6c757d';
        }
    }
}

// ==================== 图片上传和预览功能 ====================

// 设置拖拽上传
function setupDragAndDrop() {
    const uploadArea = document.querySelector('.file-upload-area');
    const fileInput = document.getElementById('reviewImageUpload');

    if (uploadArea && fileInput) {
        // 防止默认拖拽行为
        ['dragenter', 'dragover', 'dragleave', 'drop'].forEach(eventName => {
            uploadArea.addEventListener(eventName, preventDefaults, false);
            document.addEventListener(eventName, preventDefaults, false);
        });

        function preventDefaults(e) {
            e.preventDefault();
            e.stopPropagation();
        }

        // 高亮拖拽区域
        ['dragenter', 'dragover'].forEach(eventName => {
            uploadArea.addEventListener(eventName, highlight, false);
        });

        ['dragleave', 'drop'].forEach(eventName => {
            uploadArea.addEventListener(eventName, unhighlight, false);
        });

        function highlight() {
            uploadArea.classList.add('highlight');
        }

        function unhighlight() {
            uploadArea.classList.remove('highlight');
        }

        // 处理文件放置
        uploadArea.addEventListener('drop', handleDrop, false);
    }
}

function handleDrop(e) {
    e.preventDefault();
    const dt = e.dataTransfer;
    const files = dt.files;

    if (files.length > 0) {
        // 检查文件数量
        const existingFiles = document.getElementById('reviewImageUpload').files.length;
        if (existingFiles + files.length > 5) {
            alert('最多只能上传5张图片！');
            return;
        }

        // 检查文件类型和大小
        const validFiles = [];
        for (let i = 0; i < files.length; i++) {
            const file = files[i];

            if (!file.type.startsWith('image/')) {
                alert(`文件 "${file.name}" 不是图片格式，已跳过`);
                continue;
            }

            if (file.size > 5 * 1024 * 1024) {
                alert(`文件 "${file.name}" 超过5MB限制，已跳过`);
                continue;
            }

            validFiles.push(file);
        }

        if (validFiles.length > 0) {
            // 更新文件输入
            const input = document.getElementById('reviewImageUpload');
            const dataTransfer = new DataTransfer();

            // 添加现有文件
            for (let i = 0; i < input.files.length; i++) {
                dataTransfer.items.add(input.files[i]);
            }

            // 添加新文件
            validFiles.forEach(file => {
                dataTransfer.items.add(file);
            });

            input.files = dataTransfer.files;

            // 触发 change 事件
            const event = new Event('change', {bubbles: true});
            input.dispatchEvent(event);
        }
    }
}

// 处理图片上传
function handleImageUpload(input) {
    const previewContainer = document.getElementById('imagePreviewContainer');
    const preview = document.getElementById('imagePreview');
    const countSpan = document.getElementById('selectedCount');

    if (preview) preview.innerHTML = '';

    if (input.files && input.files.length > 0) {
        if (previewContainer) previewContainer.style.display = 'block';
        if (countSpan) countSpan.textContent = input.files.length;

        for (let i = 0; i < Math.min(input.files.length, 5); i++) {
            const file = input.files[i];
            const reader = new FileReader();

            reader.onload = function (e) {
                const previewItem = document.createElement('div');
                previewItem.className = 'image-preview-item';
                previewItem.setAttribute('data-index', i);

                previewItem.innerHTML = `
                    <img src="${e.target.result}"
                         alt="预览图片"
                         style="width:100%;height:100%;object-fit:cover;">
                    <button type="button"
                            onclick="removeImagePreview(this, ${i})"
                            class="remove-btn">
                        <i class="fas fa-times"></i>
                    </button>
                `;

                previewItem.addEventListener('click', function (e) {
                    if (!e.target.classList.contains('remove-btn') &&
                        !e.target.closest('.remove-btn')) {
                        openUploadedImageModal(i);
                    }
                });

                if (preview) preview.appendChild(previewItem);
            };
            reader.readAsDataURL(file);
        }
    } else {
        if (previewContainer) previewContainer.style.display = 'none';
        if (countSpan) countSpan.textContent = '0';
    }
}

// 移除图片预览
function removeImagePreview(btn, index) {
    event.stopPropagation();

    const input = document.getElementById('reviewImageUpload');
    const previewContainer = document.getElementById('imagePreviewContainer');

    if (!input || !input.files) return;

    const dt = new DataTransfer();
    for (let i = 0; i < input.files.length; i++) {
        if (i !== index) {
            dt.items.add(input.files[i]);
        }
    }

    input.files = dt.files;
    handleImageUpload(input);

    if (dt.files.length === 0 && previewContainer) {
        previewContainer.style.display = 'none';
    }
}

// ==================== 图片查看功能 ====================

// 全局变量
let currentReviewImages = [];
let currentReviewImageIndex = 0;

// 打开评价图片模态框
function openReviewImageModal(imgElement) {
    console.log('打开评价图片模态框...');

    try {
        // 获取当前评价的所有图片
        const reviewContainer = imgElement.closest('.review-images-container');
        const reviewImages = reviewContainer ? reviewContainer.querySelectorAll('img') : [];
        currentReviewImages = [];

        reviewImages.forEach(img => {
            if (img.src) {
                currentReviewImages.push(img.src);
            }
        });

        currentReviewImageIndex = currentReviewImages.indexOf(imgElement.src);
        if (currentReviewImageIndex === -1) {
            currentReviewImageIndex = 0;
            currentReviewImages = [imgElement.src];
        }

        console.log('收集到的图片数量:', currentReviewImages.length, '当前索引:', currentReviewImageIndex);

        // 更新模态框内容
        updateImageModal();

        // 显示模态框
        const imageModalElement = document.getElementById('imageModal');
        if (imageModalElement) {
            const imageModal = new bootstrap.Modal(imageModalElement);
            imageModal.show();

            // 显示导航按钮（如果有多张图片）
            const prevBtn = imageModalElement.querySelector('.btn-prev');
            const nextBtn = imageModalElement.querySelector('.btn-next');

            if (currentReviewImages.length > 1) {
                if (prevBtn) prevBtn.style.display = 'flex';
                if (nextBtn) nextBtn.style.display = 'flex';
            } else {
                if (prevBtn) prevBtn.style.display = 'none';
                if (nextBtn) nextBtn.style.display = 'none';
            }
        } else {
            console.error('未找到图片模态框元素');
        }

    } catch (error) {
        console.error('打开图片模态框出错:', error);
        // 简单回退方案
        window.open(imgElement.src, '_blank');
    }
}

// 打开上传图片预览模态框
function openUploadedImageModal(index) {
    console.log('打开上传图片预览，索引:', index);

    try {
        // 收集所有上传的图片
        const previewItems = document.querySelectorAll('.image-preview-item img');
        const uploadedImages = [];

        previewItems.forEach(img => {
            if (img && img.src) {
                uploadedImages.push(img.src);
            }
        });

        if (uploadedImages.length === 0) {
            console.warn('没有找到上传的图片');
            return;
        }

        // 设置当前图片
        currentReviewImages = uploadedImages;
        currentReviewImageIndex = index >= 0 && index < uploadedImages.length ? index : 0;

        console.log('上传图片预览:', {
            images: uploadedImages.length,
            index: currentReviewImageIndex
        });

        // 更新并显示模态框
        updateImageModal();

        const imageModalElement = document.getElementById('imageModal');
        if (imageModalElement) {
            const imageModal = new bootstrap.Modal(imageModalElement);
            imageModal.show();
        }

    } catch (error) {
        console.error('打开上传图片预览出错:', error);
    }
}

// 更新图片模态框
function updateImageModal() {
    const modalImage = document.getElementById('modalImage');
    const imageCounter = document.getElementById('imageCounter');

    if (modalImage && imageCounter && currentReviewImages.length > 0) {
        modalImage.src = currentReviewImages[currentReviewImageIndex];
        imageCounter.textContent = `${currentReviewImageIndex + 1}/${currentReviewImages.length}`;

        console.log('更新图片模态框:', {
            src: modalImage.src,
            index: currentReviewImageIndex,
            total: currentReviewImages.length
        });
    }
}

// 上一张图片
function prevImage() {
    if (currentReviewImages.length > 1) {
        currentReviewImageIndex = (currentReviewImageIndex - 1 + currentReviewImages.length) % currentReviewImages.length;
        updateImageModal();
    }
}

// 下一张图片
function nextImage() {
    if (currentReviewImages.length > 1) {
        currentReviewImageIndex = (currentReviewImageIndex + 1) % currentReviewImages.length;
        updateImageModal();
    }
}

// ==================== 表单验证 ====================

// 验证评价表单
function validateReviewForm(e) {
    console.log('评价表单提交验证...');

    // 验证评分
    let allRated = true;
    document.querySelectorAll('.review-modal-item').forEach(item => {
        const ratingInputs = item.querySelectorAll('input[type="radio"][name*=".rating"]:checked');
        if (ratingInputs.length === 0) {
            allRated = false;
            item.scrollIntoView({behavior: 'smooth', block: 'center'});
        }
    });

    if (!allRated) {
        e.preventDefault();
        showErrorMessage('请为所有商品评分');
        return false;
    }

    // 验证评价内容
    let allContentFilled = true;
    document.querySelectorAll('textarea[name*=".content"]').forEach(textarea => {
        if (!textarea.value.trim()) {
            allContentFilled = false;
            textarea.closest('.review-modal-item').scrollIntoView({behavior: 'smooth', block: 'center'});
            textarea.focus();
        }
    });

    if (!allContentFilled) {
        e.preventDefault();
        showErrorMessage('请填写所有评价内容');
        return false;
    }

    // 验证图片数量
    const fileInput = document.getElementById('reviewImageUpload');
    if (fileInput && fileInput.files.length > 5) {
        e.preventDefault();
        showErrorMessage('最多只能上传5张图片');
        return false;
    }

    // 显示加载状态
    const submitBtn = document.getElementById('modalSubmitBtn');
    if (submitBtn) {
        submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin me-2"></i>提交中...';
        submitBtn.disabled = true;
    }

    console.log('评价表单验证通过，开始提交...');
    return true;
}

// ==================== 消息通知功能 ====================

// 显示成功消息
function showSuccessMessage(message) {
    // 移除现有的消息
    const existingAlert = document.querySelector('.custom-success-alert');
    if (existingAlert) {
        existingAlert.remove();
    }

    // 创建新的消息
    const alertDiv = document.createElement('div');
    alertDiv.className = 'custom-success-alert alert alert-success alert-dismissible fade show';

    alertDiv.innerHTML = `
        <i class="fas fa-check-circle me-2"></i>
        <strong>${message}</strong>
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
        <div class="mt-1 small">页面将在3秒后刷新...</div>
    `;

    document.body.appendChild(alertDiv);

    // 5秒后自动移除
    setTimeout(() => {
        if (alertDiv.parentNode) {
            alertDiv.remove();
        }
    }, 5000);
}

// 显示错误消息
function showErrorMessage(message) {
    // 移除现有的消息
    const existingAlert = document.querySelector('.custom-error-alert');
    if (existingAlert) {
        existingAlert.remove();
    }

    // 创建新的消息
    const alertDiv = document.createElement('div');
    alertDiv.className = 'custom-error-alert alert alert-danger alert-dismissible fade show';

    alertDiv.innerHTML = `
        <i class="fas fa-exclamation-circle me-2"></i>
        <strong>${message}</strong>
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    `;

    document.body.appendChild(alertDiv);

    // 5秒后自动移除
    setTimeout(() => {
        if (alertDiv.parentNode) {
            alertDiv.remove();
        }
    }, 5000);
}

// ==================== 配送时间修改功能 ====================

// 打开配送时间修改模态框
function openDeliveryTimeModal(orderId) {
    console.log('打开配送时间修改模态框，订单ID:', orderId);

    // 获取当前配送时间
    const currentTime = document.getElementById('deliveryTimeDisplay')?.textContent.trim();

    // 设置模态框初始值
    const modal = new bootstrap.Modal(document.getElementById('deliveryTimeModal'));

    // 显示模态框
    modal.show();
}

// 提交配送时间修改
function submitDeliveryTimeUpdate() {
    const orderId = document.querySelector('.modify-time-btn')?.dataset.orderId;
    const deliveryDate = document.getElementById('deliveryDate').value;
    const timeRange = document.getElementById('deliveryTimeRange').value;

    if (!deliveryDate || !timeRange) {
        showErrorMessage('请填写完整的配送时间信息');
        return;
    }

    let deliveryTime;
    if (timeRange === 'custom') {
        const startTime = document.getElementById('customStartTime').value;
        const endTime = document.getElementById('customEndTime').value;
        if (!startTime || !endTime) {
            showErrorMessage('请填写自定义时间');
            return;
        }
        deliveryTime = `${startTime}-${endTime}`;
    } else {
        deliveryTime = timeRange;
    }

    // 发送更新请求
    fetch('/order/update-delivery-time', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'X-Requested-With': 'XMLHttpRequest'
        },
        body: JSON.stringify({
            orderId: orderId,
            deliveryDate: deliveryDate,
            deliveryTime: deliveryTime
        })
    })
        .then(response => response.json())
        .then(data => {
            if (data.success) {
                showSuccessMessage('配送时间修改成功');
                setTimeout(() => {
                    location.reload();
                }, 2000);
            } else {
                showErrorMessage(data.message || '修改失败');
            }
        })
        .catch(error => {
            console.error('Error:', error);
            showErrorMessage('网络错误，请稍后重试');
        });
}

// ==================== 辅助函数 ====================

// 格式化文件大小
function formatFileSize(bytes) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
}

// 防止重复提交
let isSubmitting = false;

// 安全按钮点击包装
function safeButtonClick(func, ...args) {
    if (isSubmitting) {
        console.log('操作进行中，请稍候...');
        return;
    }

    isSubmitting = true;
    try {
        func(...args);
    } catch (error) {
        console.error('按钮点击错误:', error);
        showErrorMessage('操作发生错误');
    } finally {
        // 2秒后重置提交状态
        setTimeout(() => {
            isSubmitting = false;
        }, 2000);
    }
}

// 包装现有的按钮点击函数
const originalConfirmReceipt = confirmReceipt;
confirmReceipt = function (orderId) {
    safeButtonClick(originalConfirmReceipt, orderId);
};

const originalPayOrder = payOrder;
payOrder = function (orderId) {
    safeButtonClick(originalPayOrder, orderId);
};

const originalCancelOrder = cancelOrder;
cancelOrder = function (orderId) {
    safeButtonClick(originalCancelOrder, orderId);
};

const originalReorder = reorder;
reorder = function (orderId) {
    safeButtonClick(originalReorder, orderId);
};

// 页面加载后检查图片加载情况
setTimeout(() => {
    const reviewImages = document.querySelectorAll('.review-display-image');
    console.log('页面加载完成，找到评价图片数量:', reviewImages.length);

    reviewImages.forEach((img, index) => {
        // 如果图片加载失败，尝试重新加载
        img.onerror = function () {
            console.error('图片加载失败:', this.src);
            // 可以尝试使用备用图片或重新加载
            const originalSrc = this.src;
            this.src = originalSrc + '?t=' + new Date().getTime();

            setTimeout(() => {
                if (this.complete && this.naturalWidth === 0) {
                    this.src = 'https://images.unsplash.com/photo-1485955900006-10f4d324d411?w=100&h=100&fit=crop';
                }
            }, 1000);
        };
    });
}, 1000);

document.addEventListener('DOMContentLoaded', function () {
    console.log('页面加载完成，初始化功能...');

    // 初始化星星评分
    initStarRating();
    initCharCounters();
    setupEventListeners();

    // ★★★★★ 新增：事件委托处理所有按钮点击 ★★★★★
    setupButtonEventDelegation();

    console.log('页面初始化完成');
});

// 表单验证
document.getElementById('reviewModalForm')?.addEventListener('submit', function (e) {
    const rating = document.querySelector('input[name="items[0].rating"]:checked');
    const content = document.querySelector('textarea[name="items[0].content"]');

    if (!rating) {
        e.preventDefault();
        alert('请选择评分');
        return false;
    }

    if (!content.value.trim()) {
        e.preventDefault();
        alert('请填写评价内容');
        content.focus();
        return false;
    }

    const fileInput = document.getElementById('reviewImageUpload');
    if (fileInput && fileInput.files.length > 5) {
        e.preventDefault();
        alert('最多只能上传5张图片');
        return false;
    }

    // 显示加载状态
    const submitBtn = document.getElementById('modalSubmitBtn');
    if (submitBtn) {
        submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin me-2"></i>提交中...';
        submitBtn.disabled = true;
    }

    return true;
});

//调试函数
function safeDebug() {
    console.log('🛠️ 调试信息:');

    // 检查调试元素是否存在
    const debugStatus = document.getElementById('debugStatus');
    if (debugStatus) {
        console.log('订单状态:', debugStatus.textContent);
    }

    const debugShowReceipt = document.getElementById('debugShowReceipt');
    if (debugShowReceipt) {
        console.log('显示确认收货按钮:', debugShowReceipt.textContent === 'true');
    }

    // 从页面上获取实际状态
    const statusBadge = document.querySelector('.status-badge');
    if (statusBadge) {
        const currentStatus = statusBadge.textContent.trim();
        console.log('页面显示的订单状态:', currentStatus);
        console.log('状态长度:', currentStatus.length);
        console.log('是否为已发货:', currentStatus === '已发货');
    }
}

// 在页面加载时调用安全调试
document.addEventListener('DOMContentLoaded', safeDebug);

// 事件委托处理按钮点击
function setupButtonEventDelegation() {
    document.addEventListener('click', function(e) {
        const button = e.target.closest('[data-action]');
        if (!button) return;

        const action = button.getAttribute('data-action');
        const orderId = button.getAttribute('data-order-id') ||
            button.closest('[data-order-id]')?.getAttribute('data-order-id');

        console.log('按钮点击:', action, '订单ID:', orderId);

        switch(action) {
            case 'confirmReceipt':
                e.preventDefault();
                confirmReceipt(orderId);
                break;
            case 'payOrder':
                e.preventDefault();
                payOrder(orderId);
                break;
            case 'cancelOrder':
                e.preventDefault();
                cancelOrder(orderId);
                break;
            case 'reorder':
                e.preventDefault();
                reorder(orderId);
                break;
        }
    });
}

// 为确认收货按钮绑定事件
function setupConfirmReceiptButton() {
    const confirmReceiptBtn = document.getElementById('confirmReceiptBtn');
    if (confirmReceiptBtn) {
        const orderId = confirmReceiptBtn.dataset.orderId;
        console.log('设置确认收货按钮事件，订单ID:', orderId);

        // 移除任何现有的事件监听器
        const newBtn = confirmReceiptBtn.cloneNode(true);
        confirmReceiptBtn.parentNode.replaceChild(newBtn, confirmReceiptBtn);

        // 添加新的事件监听器
        newBtn.addEventListener('click', function(e) {
            e.preventDefault();
            e.stopPropagation();
            confirmReceipt(orderId);
        });

        // 测试：在控制台手动调用
        console.log('测试：可在控制台输入 confirmReceipt(' + orderId + ') 测试功能');
    }
}

// 事件委托处理所有按钮点击
function setupEventDelegation() {
    document.addEventListener('click', function(e) {
        // 处理再来一单按钮
        if (e.target.closest('.reorder-btn')) {
            e.preventDefault();
            e.stopPropagation();

            const button = e.target.closest('.reorder-btn');
            const orderId = button.getAttribute('data-order-id');

            console.log('事件委托捕获到再来一单点击:', {
                button: button,
                orderId: orderId,
                event: e
            });

            if (orderId) {
                reorder(orderId);
            } else {
                console.error('按钮没有data-order-id属性');
                alert('无法获取订单信息');
            }
        }
    });
}

// 在页面加载时初始化
document.addEventListener('DOMContentLoaded', function() {
    console.log('页面加载完成，初始化再来一单功能...');

    // 设置事件委托
    setupEventDelegation();

    // 检查所有再来一单按钮
    const reorderButtons = document.querySelectorAll('.reorder-btn, [onclick*="reorder"]');
    console.log('找到的再来一单按钮数量:', reorderButtons.length);

    // 为每个按钮添加调试信息
    reorderButtons.forEach((btn, index) => {
        console.log(`按钮 ${index + 1}:`, {
            class: btn.className,
            onclick: btn.getAttribute('onclick'),
            dataOrderId: btn.getAttribute('data-order-id'),
            innerHTML: btn.innerHTML
        });
    });

    // 如果按钮没有正确的事件绑定，重新绑定
    setTimeout(() => {
        reorderButtons.forEach(btn => {
            if (!btn.hasAttribute('data-order-id')) {
                // 从onclick属性中提取订单ID
                const onclickAttr = btn.getAttribute('onclick');
                if (onclickAttr) {
                    const match = onclickAttr.match(/reorder\(([^)]+)\)/);
                    if (match) {
                        const orderId = match[1].replace(/[\[\]]/g, '');
                        btn.setAttribute('data-order-id', orderId);
                        console.log('已添加data-order-id属性:', orderId);
                    }
                }
            }
        });
    }, 100);
});
