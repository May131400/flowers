// order-detail.js订单详情页面

// ==================== 全局变量 ====================
let selectedFiles = []; // 存储选择的图片文件
let viewerImages = []; // 查看器图片数组
let viewerCurrentIndex = 0; // 当前查看的图片索引
let isViewerOpen = false; // 查看器是否打开
let currentReviewImages = [];
let currentReviewImageIndex = 0;

// ==================== 页面初始化 ====================
document.addEventListener('DOMContentLoaded', function () {
    console.log('页面加载完成，初始化功能...');

    // 初始化改进的星星评分
    initImprovedStarRating();
    initCharCounters();
    setupEventListeners();

    // 为确认收货按钮绑定事件
    setupConfirmReceiptButton();

    // 事件委托处理所有按钮点击
    setupButtonEventDelegation();

    // 设置事件委托
    setupEventDelegation();

    // 修复评价图片点击事件
    fixReviewImageClicks();

    console.log('页面初始化完成');
});

// ==================== 修复评价图片点击事件 ====================
function fixReviewImageClicks() {
    // 使用事件委托处理评价图片点击
    document.addEventListener('click', function(e) {
        // 检查是否点击了评价图片
        const imgElement = e.target.closest('.review-display-image');
        if (imgElement) {
            e.preventDefault();
            e.stopPropagation();
            console.log('点击评价图片:', imgElement.src);
            openReviewImageModal(imgElement);
            return;
        }

        // 检查是否点击了放大镜覆盖层
        const overlayElement = e.target.closest('.image-hover-overlay');
        if (overlayElement) {
            e.preventDefault();
            e.stopPropagation();
            const img = overlayElement.previousElementSibling;
            if (img && img.classList.contains('review-display-image')) {
                console.log('点击放大镜覆盖层:', img.src);
                openReviewImageModal(img);
            }
            return;
        }

        // 检查是否点击了图片项容器
        const imageItemElement = e.target.closest('.review-image-item');
        if (imageItemElement) {
            e.preventDefault();
            e.stopPropagation();
            const img = imageItemElement.querySelector('.review-display-image');
            if (img) {
                console.log('点击图片项容器:', img.src);
                openReviewImageModal(img);
            }
            return;
        }
    });
}

// ==================== 改进的星星评分系统 ====================

/**
 * 初始化改进的星星评分
 */
function initImprovedStarRating() {
    console.log('初始化改进的星星评分...');

    const starRating = document.getElementById('starRating');
    if (!starRating) return;

    const stars = starRating.querySelectorAll('label');
    const inputs = starRating.querySelectorAll('input[type="radio"]');
    const ratingText = document.getElementById('ratingText');

    // 添加鼠标悬停效果
    stars.forEach(star => {
        star.addEventListener('mouseenter', function(e) {
            const rating = parseInt(this.getAttribute('for').split('-')[1]);
            highlightStars(rating);
        });

        star.addEventListener('mouseleave', function(e) {
            const checkedInput = starRating.querySelector('input[type="radio"]:checked');
            if (checkedInput) {
                const rating = parseInt(checkedInput.value);
                highlightStars(rating);
                updateRatingText(rating);
            } else {
                resetStars();
                updateRatingText(0);
            }
        });
    });

    // 添加点击事件
    inputs.forEach(input => {
        input.addEventListener('change', function() {
            const rating = parseInt(this.value);
            highlightStars(rating);
            updateRatingText(rating);
        });
    });

    // 初始状态
    resetStars();
}

/**
 * 高亮星星（指到哪亮到哪）
 */
function highlightStars(rating) {
    const starRating = document.getElementById('starRating');
    if (!starRating) return;

    const stars = starRating.querySelectorAll('label i');

    stars.forEach((star, index) => {
        // index从0开始，对应1-5星
        if (index < rating) {
            star.style.color = '#f59e0b';
            star.style.transform = 'scale(1.1)';
        } else {
            star.style.color = '#e5e7eb';
            star.style.transform = 'scale(1)';
        }
    });
}

/**
 * 重置星星颜色
 */
function resetStars() {
    const starRating = document.getElementById('starRating');
    if (!starRating) return;

    const stars = starRating.querySelectorAll('label i');
    stars.forEach(star => {
        star.style.color = '#e5e7eb';
        star.style.transform = 'scale(1)';
    });
}

/**
 * 更新评分文字
 */
function updateRatingText(rating) {
    const ratingText = document.getElementById('ratingText');
    if (!ratingText) return;

    const texts = {
        0: '请选择评分（1星-非常不满意，5星-非常满意）',
        1: '非常不满意',
        2: '不满意',
        3: '一般',
        4: '满意',
        5: '非常满意'
    };

    const colors = {
        0: 'text-muted',
        1: 'text-danger',
        2: 'text-danger',
        3: 'text-warning',
        4: 'text-success',
        5: 'text-success'
    };

    ratingText.innerHTML = `<span class="${colors[rating]} fw-bold">${rating > 0 ? rating + '星 - ' : ''}${texts[rating]}</span>`;
}

/**
 * 初始化字符计数器
 */
function initCharCounters() {
    console.log('初始化字符计数器...');

    document.querySelectorAll('.review-textarea').forEach(textarea => {
        updateCharCounter(textarea);
        textarea.addEventListener('input', function () {
            updateCharCounter(this);
        });
    });
}

/**
 * 设置事件监听器
 */
function setupEventListeners() {
    console.log('设置事件监听器...');

    // 配送时间段选择事件（移动到HTML中处理）
    // const deliveryTimeRange = document.getElementById('deliveryTimeRange');
    // if (deliveryTimeRange) {
    //     deliveryTimeRange.addEventListener('change', function () {
    //         const customTimeContainer = document.getElementById('customTimeContainer');
    //         customTimeContainer.style.display = this.value === 'custom' ? 'block' : 'none';
    //     });
    // }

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

/**
 * 支付订单（原来的支付函数，现在只用于订单列表页）
 */
function payOrder(orderId) {
    if (confirm('确定要支付这个订单吗？')) {
        window.location.href = '/order/checkout?orderId=' + orderId + '&type=existing';
    }
}

/**
 * 取消订单
 */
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

/**
 * 再来一单
 */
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
        credentials: 'include'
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
        });
}

/**
 * 更新购物车数量
 */
function updateCartCount(count) {
    const cartCountElement = document.getElementById('cartCount') ||
        document.querySelector('.cart-count');
    if (cartCountElement) {
        cartCountElement.textContent = count;
        cartCountElement.style.display = 'inline-block';
        console.log('购物车数量已更新为:', count);
    }
}

/**
 * 联系客服
 */
function contactService() {
    alert('正在为您连接客服...');
}

/**
 * 滚动到评价区域
 */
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

/**
 * 检查确认收货按钮
 */
function checkConfirmReceiptButton() {
    console.log('=== 检查确认收货按钮（简化版） ===');

    const confirmReceiptBtn = document.querySelector('.confirm-receipt-btn');
    if (confirmReceiptBtn) {
        const orderId = confirmReceiptBtn.dataset.orderId;
        console.log('✅ 找到确认收货按钮，订单ID:', orderId);
    } else {
        console.log('⚠️ 未找到确认收货按钮');
    }
}

/**
 * 确认收货
 */
function confirmReceipt(orderId) {
    console.log('确认收货函数被调用，订单ID:', orderId);

    // 验证orderId
    if (!orderId || isNaN(orderId) || orderId <= 0) {
        showErrorMessage('订单ID无效');
        return;
    }

    // 简化确认对话框
    if (!confirm('确定已经收到商品了吗？')) {
        return;
    }

    // 显示加载状态
    const confirmBtn = document.querySelector(`#confirmReceiptBtn, .confirm-receipt-btn[data-order-id="${orderId}"]`);
    if (confirmBtn) {
        confirmBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>处理中...';
        confirmBtn.disabled = true;
    }

    // 发送请求
    fetch('/order/complete', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({orderId: orderId})
    })
        .then(response => response.json())
        .then(data => {
            if (data.success) {
                // 显示简单成功消息并立即刷新
                showSimpleSuccessMessage('确认收货成功！');
                setTimeout(() => location.reload(), 500);
            } else {
                showErrorMessage(data.message || '确认收货失败');
                // 恢复按钮状态
                if (confirmBtn) {
                    confirmBtn.innerHTML = '<i class="fas fa-check me-2"></i>确认收货';
                    confirmBtn.disabled = false;
                }
            }
        })
        .catch(error => {
            console.error('确认收货请求失败:', error);
            showErrorMessage('操作失败: ' + error.message);
            // 恢复按钮状态
            if (confirmBtn) {
                confirmBtn.innerHTML = '<i class="fas fa-check me-2"></i>确认收货';
                confirmBtn.disabled = false;
            }
        });
}

/**
 * 简化成功消息
 */
function showSimpleSuccessMessage(message) {
    const existingAlert = document.querySelector('.custom-success-alert');
    if (existingAlert) existingAlert.remove();

    const alertDiv = document.createElement('div');
    alertDiv.className = 'custom-success-alert alert alert-success alert-dismissible fade show';
    alertDiv.innerHTML = `
        <i class="fas fa-check-circle me-2"></i>
        <strong>${message}</strong>
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    `;

    document.body.appendChild(alertDiv);
    setTimeout(() => { if (alertDiv.parentNode) alertDiv.remove(); }, 1500);
}

/**
 * 更新订单状态显示
 */
function updateOrderStatus(newStatus) {
    const statusCard = document.querySelector('.status-card');
    const inlineStatus = document.querySelector('.inline-status');

    if (statusCard) {
        statusCard.querySelector('.status-label').textContent = newStatus;
        statusCard.className = 'status-card';
        statusCard.classList.add('status-' + newStatus);
    }

    if (inlineStatus) {
        inlineStatus.textContent = newStatus;
    }

    console.log('订单状态更新为:', newStatus);
}

// ==================== 评价功能 ====================

/**
 * 打开评价模态框
 */
function openReviewModal() {
    // 重置表单
    const form = document.getElementById('reviewModalForm');
    form.reset();

    // 重置星星评分
    const ratingInputs = form.querySelectorAll('input[name="rating"]');
    ratingInputs.forEach(input => input.checked = false);
    resetStars();
    updateRatingText(0);

    // 重置图片预览
    selectedFiles = [];
    const previewContainer = document.getElementById('imagePreviewContainer');
    previewContainer.style.display = 'none';
    document.getElementById('imagePreview').innerHTML = '';
    document.getElementById('selectedCount').textContent = '0';

    // 重置字符计数器
    const textarea = form.querySelector('textarea[name="content"]');
    const charCount = textarea.value.length;
    const charCounter = form.querySelector('.char-count');
    charCounter.textContent = charCount;

    // 显示模态框
    const modal = new bootstrap.Modal(document.getElementById('reviewModal'));
    modal.show();
}

/**
 * 更新字符计数器
 */
function updateCharCounter(textarea) {
    const counter = textarea.nextElementSibling?.querySelector('.char-count');
    if (counter) {
        const length = textarea.value.length;
        counter.textContent = length;

        // 更新父元素的颜色
        const counterParent = counter.parentElement;
        if (length < 5) {
            counterParent.style.color = '#dc3545';
        } else if (length > 450) {
            counterParent.style.color = '#ffc107';
        } else {
            counterParent.style.color = '#6c757d';
        }
    }
}

// ==================== 图片上传和预览功能 ====================

/**
 * 设置拖拽上传
 */
function setupDragAndDrop() {
    const uploadArea = document.querySelector('.file-upload-area');
    const fileInput = document.getElementById('reviewImages');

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

/**
 * 更新文件输入框
 */
function updateFileInput() {
    const dataTransfer = new DataTransfer();
    selectedFiles.forEach(file => {
        dataTransfer.items.add(file);
    });

    const fileInput = document.getElementById('reviewImages');
    fileInput.files = dataTransfer.files;

    // 更新选择数量显示
    updateSelectedCount();
}

/**
 * 更新已选择图片数量显示
 */
function updateSelectedCount() {
    const countElement = document.getElementById('selectedCount');
    const maxImages = 5;
    const currentCount = selectedFiles.length;

    countElement.textContent = currentCount;

    // 根据数量改变颜色
    if (currentCount >= maxImages) {
        countElement.style.color = '#dc2626';
    } else if (currentCount > 0) {
        countElement.style.color = '#10b981';
    } else {
        countElement.style.color = '#6b7280';
    }
}

/**
 * 显示图片预览
 */
function displayImagePreviews() {
    const previewContainer = document.getElementById('imagePreviewContainer');
    const previewGrid = document.getElementById('imagePreview');

    // 清空现有预览
    previewGrid.innerHTML = '';

    if (selectedFiles.length === 0) {
        previewContainer.style.display = 'none';
        return;
    }

    previewContainer.style.display = 'block';

    // 创建预览项
    selectedFiles.forEach((file, index) => {
        const reader = new FileReader();

        reader.onload = function(e) {
            const previewItem = document.createElement('div');
            previewItem.className = 'image-preview-item';
            previewItem.dataset.index = index;

            // 图片
            const img = document.createElement('img');
            img.src = e.target.result;
            img.alt = `预览图片 ${index + 1}`;

            // 删除按钮
            const removeBtn = document.createElement('button');
            removeBtn.className = 'remove-btn';
            removeBtn.innerHTML = '<i class="fas fa-times"></i>';
            removeBtn.title = '删除图片';
            removeBtn.onclick = function(e) {
                e.stopPropagation();
                removeImage(index);
            };

            // 点击预览 - 修复这里，确保传递正确的索引
            previewItem.onclick = function() {
                console.log('点击预览图片，索引:', index);
                openUploadedImageModal(index);
            };

            previewItem.appendChild(img);
            previewItem.appendChild(removeBtn);
            previewGrid.appendChild(previewItem);
        };

        reader.readAsDataURL(file);
    });

    updateSelectedCount();
}

/**
 * 删除图片
 */
function removeImage(index) {
    // 从数组中删除
    selectedFiles.splice(index, 1);

    // 更新文件输入框
    updateFileInput();

    // 重新显示预览
    displayImagePreviews();
}

/**
 * 打开上传图片预览模态框
 */
function openUploadedImageModal(startIndex) {
    if (selectedFiles.length === 0) return;

    // 创建模态框实例
    const imageViewerModal = new bootstrap.Modal(document.getElementById('imageViewerModal'));

    // 更新查看器数据
    viewerCurrentIndex = startIndex >= 0 && startIndex < selectedFiles.length ? startIndex : 0;

    // 清空并重新设置图片数组
    viewerImages = [];

    // 为每个文件创建数据URL
    const loadPromises = selectedFiles.map(file => {
        return new Promise((resolve, reject) => {
            const reader = new FileReader();
            reader.onload = function(e) {
                viewerImages.push(e.target.result);
                resolve();
            };
            reader.onerror = reject;
            reader.readAsDataURL(file);
        });
    });

    // 所有图片加载完成后显示查看器
    Promise.all(loadPromises)
        .then(() => {
            console.log('上传图片预览:', {
                images: viewerImages.length,
                index: viewerCurrentIndex
            });

            // 更新并显示优化后的查看器
            updateImageViewer();
            showImageViewerModal();
        })
        .catch(error => {
            console.error('加载上传图片失败:', error);
            alert('图片加载失败');
        });
}

/**
 * 重置表单
 */
function resetReviewForm() {
    // 重置星星评分
    const ratingInputs = document.querySelectorAll('input[name="rating"]');
    ratingInputs.forEach(input => input.checked = false);
    resetStars();
    updateRatingText(0);

    // 重置文本内容
    const contentTextarea = document.querySelector('textarea[name="content"]');
    contentTextarea.value = '';

    // 重置字符计数器
    const charCounter = document.querySelector('.char-count');
    charCounter.textContent = '0';

    // 重置图片选择
    selectedFiles = [];
    const fileInput = document.getElementById('reviewImages');
    fileInput.value = '';

    // 隐藏预览
    const previewContainer = document.getElementById('imagePreviewContainer');
    previewContainer.style.display = 'none';
    document.getElementById('imagePreview').innerHTML = '';

    // 更新计数
    updateSelectedCount();
}

/**
 * 拖放处理
 */
function handleDragOver(e) {
    e.preventDefault();
    e.stopPropagation();

    const uploadArea = e.currentTarget;
    uploadArea.classList.add('drag-over');
}

/**
 * 处理文件拖放
 */
function handleDrop(e) {
    e.preventDefault();
    e.stopPropagation();

    const uploadArea = e.currentTarget;
    uploadArea.classList.remove('drag-over');

    const files = e.dataTransfer.files;
    const fileInput = document.getElementById('reviewImages');

    if (files.length > 0) {
        // 模拟文件输入框的变化
        const dataTransfer = new DataTransfer();

        // 添加已有文件
        selectedFiles.forEach(file => {
            dataTransfer.items.add(file);
        });

        // 添加新文件（不超过限制）
        const maxImages = 5;
        const remainingSlots = maxImages - selectedFiles.length;

        for (let i = 0; i < Math.min(files.length, remainingSlots); i++) {
            dataTransfer.items.add(files[i]);
            selectedFiles.push(files[i]);
        }

        fileInput.files = dataTransfer.files;
        displayImagePreviews();

        if (files.length > remainingSlots) {
            alert(`最多只能选择5张图片，已自动选择前${remainingSlots}张`);
        }
    }
}

/**
 * 处理图片上传
 */
function handleImageUpload(input) {
    const files = input.files;
    const maxImages = 5;

    // 计算还能添加多少张图片
    const remainingSlots = maxImages - selectedFiles.length;

    if (remainingSlots <= 0) {
        alert('已达到最大图片数量限制（5张）！');
        input.value = '';
        return;
    }

    // 限制新增图片数量
    const filesToAdd = Math.min(files.length, remainingSlots);

    // 将新文件添加到已选择文件列表
    for (let i = 0; i < filesToAdd; i++) {
        selectedFiles.push(files[i]);
    }

    // 更新文件输入框
    updateFileInput();

    // 显示预览
    displayImagePreviews();

    // 如果超过限制，提示用户
    if (files.length > remainingSlots) {
        alert(`最多只能选择5张图片，已自动选择前${remainingSlots}张`);
    }
}

// ==================== 图片查看功能 ====================

/**
 * 打开评价图片模态框
 */
function openReviewImageModal(imgElement) {
    console.log('打开评价图片预览:', imgElement);

    try {
        // 获取当前评价的所有图片
        const reviewContainer = imgElement.closest('.review-images-container');
        const reviewImages = reviewContainer ? reviewContainer.querySelectorAll('.review-display-image') : [];
        viewerImages = [];

        reviewImages.forEach(img => {
            if (img.src) {
                viewerImages.push(img.src);
            }
        });

        viewerCurrentIndex = viewerImages.indexOf(imgElement.src);
        if (viewerCurrentIndex === -1) {
            viewerCurrentIndex = 0;
            viewerImages = [imgElement.src];
        }

        console.log('收集到的评价图片数量:', viewerImages.length, '当前索引:', viewerCurrentIndex);

        // 更新并显示优化后的查看器
        updateImageViewer();
        showImageViewerModal();

    } catch (error) {
        console.error('打开图片查看器出错:', error);
        // 回退方案
        window.open(imgElement.src, '_blank');
    }
}

/**
 * 显示图片查看器模态框
 */
function showImageViewerModal() {
    const modalElement = document.getElementById('imageViewerModal');
    const imageViewerModal = new bootstrap.Modal(modalElement);

    // 清除之前的事件监听器
    modalElement.removeEventListener('hidden.bs.modal', handleModalClose);

    // 添加新的关闭事件处理
    function handleModalClose() {
        console.log('模态框关闭，重置状态');
        isViewerOpen = false;
        document.removeEventListener('keydown', handleViewerKeyboard);

        // 重置图片查看器状态
        const viewerImage = document.getElementById('viewerImage');
        if (viewerImage) {
            viewerImage.src = '';
            viewerImage.style.opacity = '0';
        }

        // 隐藏加载动画
        const imageLoader = document.getElementById('imageLoader');
        if (imageLoader) {
            imageLoader.classList.remove('active');
        }

        // 清理缩略图
        const thumbnailContainer = document.getElementById('thumbnailContainer');
        if (thumbnailContainer) {
            thumbnailContainer.innerHTML = '';
        }

        // 重置索引
        viewerCurrentIndex = 0;

        // 强制移除Bootstrap模态框的backdrop
        setTimeout(() => {
            const backdrops = document.querySelectorAll('.modal-backdrop');
            backdrops.forEach(backdrop => {
                backdrop.parentNode.removeChild(backdrop);
            });

            // 恢复body的滚动
            document.body.classList.remove('modal-open');
            document.body.style.overflow = '';
            document.body.style.paddingRight = '';
        }, 100);
    }

    // 绑定关闭事件
    modalElement.addEventListener('hidden.bs.modal', handleModalClose);

    // 显示模态框
    imageViewerModal.show();
    isViewerOpen = true;

    // 添加键盘事件监听
    document.addEventListener('keydown', handleViewerKeyboard);

    // 显示缩略图导航（如果有多张图片）
    const thumbnailNav = document.getElementById('thumbnailNav');
    if (viewerImages.length > 1) {
        thumbnailNav.style.display = 'block';
        updateThumbnails();

        const prevBtn = document.querySelector('.viewer-prev-btn');
        const nextBtn = document.querySelector('.viewer-next-btn');
        if (prevBtn) prevBtn.style.display = 'flex';
        if (nextBtn) nextBtn.style.display = 'flex';
    } else {
        thumbnailNav.style.display = 'none';
        const prevBtn = document.querySelector('.viewer-prev-btn');
        const nextBtn = document.querySelector('.viewer-next-btn');
        if (prevBtn) prevBtn.style.display = 'none';
        if (nextBtn) nextBtn.style.display = 'none';
    }

    // 确保模态框可以点击关闭
    const modalContent = modalElement.querySelector('.modal-content');
    if (modalContent) {
        modalContent.addEventListener('click', function(e) {
            // 如果点击的是模态框内容而不是图片，不阻止事件冒泡
            if (!e.target.closest('.image-main-view') && !e.target.closest('.viewer-nav-btn')) {
                e.stopPropagation();
            }
        });
    }
}

/**
 * 更新图片查看器
 */
function updateImageViewer() {
    const viewerImage = document.getElementById('viewerImage');
    const imageCounter = document.getElementById('viewerImageCounter');
    const imageLoader = document.getElementById('imageLoader');

    if (viewerImage && imageCounter && viewerImages.length > 0) {
        // 显示加载动画
        imageLoader.classList.add('active');
        viewerImage.style.opacity = '0';

        // 预加载图片
        const img = new Image();
        img.onload = function() {
            viewerImage.src = viewerImages[viewerCurrentIndex];
            imageCounter.textContent = `${viewerCurrentIndex + 1}/${viewerImages.length}`;

            // 图片加载完成后淡入
            setTimeout(() => {
                viewerImage.style.opacity = '1';
                imageLoader.classList.remove('active');
            }, 100);
        };

        img.onerror = function() {
            console.error('图片加载失败:', viewerImages[viewerCurrentIndex]);
            imageLoader.classList.remove('active');
        };

        img.src = viewerImages[viewerCurrentIndex];

        // 更新缩略图激活状态
        updateThumbnailActiveState();
    }
}

/**
 * 更新缩略图
 */
function updateThumbnails() {
    const thumbnailContainer = document.getElementById('thumbnailContainer');
    if (!thumbnailContainer || viewerImages.length === 0) return;

    thumbnailContainer.innerHTML = '';

    viewerImages.forEach((imgSrc, index) => {
        const thumbnailItem = document.createElement('div');
        thumbnailItem.className = `thumbnail-item ${index === viewerCurrentIndex ? 'active' : ''}`;
        thumbnailItem.setAttribute('data-index', index);

        const thumbnailImg = document.createElement('img');
        thumbnailImg.src = imgSrc;
        thumbnailImg.alt = `缩略图 ${index + 1}`;
        thumbnailImg.loading = 'lazy';

        thumbnailItem.appendChild(thumbnailImg);
        thumbnailItem.addEventListener('click', () => {
            viewerCurrentIndex = index;
            updateImageViewer();
        });

        thumbnailContainer.appendChild(thumbnailItem);
    });
}

/**
 * 更新缩略图激活状态
 */
function updateThumbnailActiveState() {
    const thumbnails = document.querySelectorAll('.thumbnail-item');
    thumbnails.forEach((thumb, index) => {
        if (index === viewerCurrentIndex) {
            thumb.classList.add('active');
            // 滚动到激活的缩略图
            thumb.scrollIntoView({
                behavior: 'smooth',
                block: 'nearest',
                inline: 'center'
            });
        } else {
            thumb.classList.remove('active');
        }
    });
}

/**
 * 上一张图片
 */
function viewerPrevImage() {
    if (viewerImages.length > 0) {
        // 循环到上一张，如果是第一张就跳到最后一张
        viewerCurrentIndex = (viewerCurrentIndex - 1 + viewerImages.length) % viewerImages.length;
        console.log('上一张图片，当前索引:', viewerCurrentIndex);
        updateImageViewer();
    }
}

/**
 * 下一张图片
 */
function viewerNextImage() {
    if (viewerImages.length > 0) {
        // 循环到下一张，如果是最后一张就跳到第一张
        viewerCurrentIndex = (viewerCurrentIndex + 1) % viewerImages.length;
        console.log('下一张图片，当前索引:', viewerCurrentIndex);
        updateImageViewer();
    }
}

/**
 * 处理查看器键盘事件
 */
function handleViewerKeyboard(e) {
    if (!isViewerOpen) return;

    switch(e.key) {
        case 'ArrowLeft':
            e.preventDefault();
            viewerPrevImage();
            break;
        case 'ArrowRight':
            e.preventDefault();
            viewerNextImage();
            break;
        case 'Escape':
            e.preventDefault();
            bootstrap.Modal.getInstance(document.getElementById('imageViewerModal')).hide();
            break;
    }
}

// ==================== 表单验证 ====================

/**
 * 验证评价表单
 */
function validateReviewForm() {
    const ratingInputs = document.querySelectorAll('input[name="rating"]:checked');
    const contentTextarea = document.querySelector('textarea[name="content"]');

    // 验证评分
    if (ratingInputs.length === 0) {
        alert('请选择评分！');
        return false;
    }

    // 验证评价内容 - 修改为最少5个字
    const content = contentTextarea.value.trim();
    if (!content) {
        alert('请填写评价内容！');
        contentTextarea.focus();
        return false;
    }

    // 验证内容长度 - 最少5个字
    if (content.length < 5) {
        alert('评价内容至少需要5个字！');
        contentTextarea.focus();
        return false;
    }

    // 验证图片数量
    if (selectedFiles.length > 5) {
        alert('最多只能上传5张图片！');
        return false;
    }

    // 验证图片大小（每张不超过5MB）
    for (let file of selectedFiles) {
        if (file.size > 5 * 1024 * 1024) {
            alert(`图片 "${file.name}" 大小超过5MB限制！`);
            return false;
        }
    }

    return true;
}

/**
 * 提交评价表单
 */
function submitReviewForm() {
    if (!validateReviewForm()) {
        return false;
    }

    // 显示加载状态
    const submitBtn = document.getElementById('modalSubmitBtn');
    const originalText = submitBtn.innerHTML;
    submitBtn.innerHTML = '<i class="fas fa-spinner fa-spin me-2"></i>提交中...';
    submitBtn.disabled = true;

    // 获取表单
    const form = document.getElementById('reviewModalForm');
    const formData = new FormData(form);

    // 添加文件
    selectedFiles.forEach(file => {
        formData.append('reviewImages', file);
    });

    // 提交
    fetch(form.action, {
        method: 'POST',
        body: formData
    })
        .then(response => {
            if (response.redirected) {
                window.location.href = response.url;
            } else {
                return response.text();
            }
        })
        .then(html => {
            // 处理响应
            if (html && html.includes('error')) {
                alert('提交失败，请重试');
                submitBtn.innerHTML = originalText;
                submitBtn.disabled = false;
            }
        })
        .catch(error => {
            console.error('提交失败:', error);
            alert('提交失败，请重试');
            submitBtn.innerHTML = originalText;
            submitBtn.disabled = false;
        });

    return false;
}

// ==================== 消息通知功能 ====================

/**
 * 显示成功消息
 */
function showSuccessMessage(message) {
    const alertDiv = document.createElement('div');
    alertDiv.className = 'custom-success-alert alert alert-success alert-dismissible fade show';

    alertDiv.innerHTML = `
        <i class="fas fa-check-circle me-2"></i>
        <strong>${message}</strong>
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    `;

    document.body.appendChild(alertDiv);

    setTimeout(() => {
        if (alertDiv.parentNode) {
            alertDiv.remove();
        }
    }, 3000);
}

/**
 * 显示错误消息
 */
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

/**
 * 打开配送时间修改模态框（现在在HTML中处理）
 */
// function openDeliveryTimeModal(orderId) {
//     console.log('打开配送时间修改模态框，订单ID:', orderId);
//     const modal = new bootstrap.Modal(document.getElementById('deliveryTimeModal'));
//     modal.show();
// }

/**
 * 提交配送时间修改（现在在HTML中处理）
 */
// function submitDeliveryTimeUpdate() {
//     const orderId = document.querySelector('.modify-time-btn')?.dataset.orderId;
//     const deliveryDate = document.getElementById('deliveryDate').value;
//     const timeRange = document.getElementById('deliveryTimeRange').value;

//     if (!deliveryDate || !timeRange) {
//         showErrorMessage('请填写完整的配送时间信息');
//         return;
//     }

//     let deliveryTime;
//     if (timeRange === 'custom') {
//         const startTime = document.getElementById('customStartTime').value;
//         const endTime = document.getElementById('customEndTime').value;
//         if (!startTime || !endTime) {
//             showErrorMessage('请填写自定义时间');
//             return;
//         }
//         deliveryTime = `${startTime}-${endTime}`;
//     } else {
//         deliveryTime = timeRange;
//     }

//     // 发送更新请求
//     fetch('/order/update-delivery-time', {
//         method: 'POST',
//         headers: {
//             'Content-Type': 'application/json',
//             'X-Requested-With': 'XMLHttpRequest'
//         },
//         body: JSON.stringify({
//             orderId: orderId,
//             deliveryDate: deliveryDate,
//             deliveryTime: deliveryTime
//         })
//     })
//         .then(response => response.json())
//         .then(data => {
//             if (data.success) {
//                 showSuccessMessage('配送时间修改成功');
//                 setTimeout(() => {
//                     location.reload();
//                 }, 2000);
//             } else {
//                 showErrorMessage(data.message || '修改失败');
//             }
//         })
//         .catch(error => {
//             console.error('Error:', error);
//             showErrorMessage('网络错误，请稍后重试');
//         });
// }

// ==================== 辅助函数 ====================

/**
 * 格式化文件大小
 */
function formatFileSize(bytes) {
    if (bytes === 0) return '0 Bytes';
    const k = 1024;
    const sizes = ['Bytes', 'KB', 'MB', 'GB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
}

// 防止重复提交
let isSubmitting = false;
function safeButtonClick(func, ...args) { /* ... */ }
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

// ==================== 事件委托处理按钮点击 ====================

/**
 * 事件委托处理按钮点击
 */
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

/**
 * 为确认收货按钮绑定事件
 */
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

        console.log('测试：可在控制台输入 confirmReceipt(' + orderId + ') 测试功能');
    }
}

/**
 * 事件委托处理所有按钮点击
 */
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

// ==================== 在页面加载时初始化 ====================
document.addEventListener('DOMContentLoaded', function() {
    console.log('页面加载完成，初始化再来一单功能...');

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

// ==================== 配送时间修改功能 ====================
// 注意：以下函数已经移动到HTML中的内联脚本中，这里注释掉以避免重复

// document.addEventListener('DOMContentLoaded', function() {
//     console.log('🔄 页面加载完成，开始初始化配送时间修改功能...');

//     // 查找修改配送时间按钮
//     const modifyTimeBtn = document.querySelector('.modify-time-btn');
//     console.log('🔍 修改配送时间按钮:', modifyTimeBtn);

//     if (modifyTimeBtn) {
//         modifyTimeBtn.addEventListener('click', function() {
//             const orderId = this.getAttribute('data-order-id');
//             console.log('📅 点击修改配送时间按钮，订单ID:', orderId);

//             // 打开模态框
//             const modal = new bootstrap.Modal(document.getElementById('deliveryTimeModal'));
//             modal.show();

//             // 加载当前配送时间
//             loadCurrentDeliveryTime(orderId);
//         });
//     } else {
//         console.warn('⚠️ 没有找到修改配送时间按钮！检查HTML中是否有class="modify-time-btn"的按钮');
//     }

//     // 2. 确认修改按钮事件
//     const confirmModifyBtn = document.getElementById('confirmModifyBtn');
//     if (confirmModifyBtn) {
//         confirmModifyBtn.addEventListener('click', function() {
//             const orderId = document.getElementById('orderIdInput').value;
//             const newDeliveryTime = document.getElementById('newDeliveryTime').value;

//             if (!newDeliveryTime) {
//                 alert('请选择新的配送时间');
//                 return;
//             }

//             console.log('📅 提交修改配送时间，订单ID:', orderId, '新时间:', newDeliveryTime);

//             // 调用API修改配送时间
//             updateDeliveryTime(orderId, newDeliveryTime);
//         });
//     }
// });

// 加载当前配送时间（移动到HTML中）
// function loadCurrentDeliveryTime(orderId) {
//     console.log('📋 加载当前配送时间，订单ID:', orderId);

//     // 从页面获取当前配送时间
//     const deliveryTimeElement = document.querySelector('.delivery-time-info');
//     if (deliveryTimeElement) {
//         const currentTime = deliveryTimeElement.textContent.trim();
//         console.log('🕐 当前配送时间:', currentTime);

//         // 设置订单ID
//         document.getElementById('orderIdInput').value = orderId;

//         // 设置默认时间
//         if (currentTime) {
//             document.getElementById('newDeliveryTime').value = currentTime;
//         }
//     }
// }

// 更新配送时间（移动到HTML中）
// function updateDeliveryTime(orderId, newDeliveryTime) {
//     console.log('🔄 开始更新配送时间...');

//     // 首先检查是否可以修改
//     checkCanModifyTime(orderId, newDeliveryTime)
//         .then(canModify => {
//             if (!canModify) {
//                 alert('当前时间无法修改配送时间');
//                 return;
//             }

//             // 获取预订ID
//             const reservationId = document.querySelector('.reservation-id')?.textContent?.trim() || '';

//             // 调用API
//             fetch(`/order/reservation/${reservationId}/update-delivery-time`, {
//                 method: 'POST',
//                 headers: {
//                     'Content-Type': 'application/json',
//                 },
//                 body: JSON.stringify({
//                     deliveryTime: newDeliveryTime
//                 })
//             })
//                 .then(response => response.json())
//                 .then(data => {
//                     if (data.success) {
//                         alert('配送时间修改成功！');
//                         location.reload(); // 刷新页面
//                     } else {
//                         alert('修改失败：' + data.message);
//                     }
//                 })
//                 .catch(error => {
//                     console.error('❌ 修改配送时间失败:', error);
//                     alert('修改失败，请稍后重试');
//                 });
//         });
// }

// 检查是否可以修改时间（移动到HTML中）
// function checkCanModifyTime(orderId, currentTime) {
//     return fetch(`/order/check-modify-time/${orderId}`, {
//         method: 'POST',
//         headers: {
//             'Content-Type': 'application/json',
//         },
//         body: JSON.stringify({
//             currentTime: currentTime
//         })
//     })
//         .then(response => response.json())
//         .then(data => {
//             console.log('⏰ 检查结果:', data);
//             return data.canModify || false;
//         })
//         .catch(error => {
//             console.error('❌ 检查时间失败:', error);
//             return false;
//         });
// }

// ==================== 立即支付功能 ====================
// 注意：支付功能已移动到HTML中的内联脚本中，这里注释掉以避免重复

// // 立即支付功能
// function initPayButton() {
//     console.log('💰 初始化立即支付按钮...');

//     const payButtons = document.querySelectorAll('.pay-order-btn');
//     console.log('🔍 找到支付按钮数量:', payButtons.length);

//     payButtons.forEach(button => {
//         button.addEventListener('click', function(e) {
//             e.preventDefault();

//             const orderId = this.getAttribute('data-order-id');
//             console.log('💳 点击立即支付，订单ID:', orderId);

//             if (!orderId) {
//                 alert('订单ID无效');
//                 return;
//             }

//             // 确认支付
//             if (!confirm('确定要支付此订单吗？')) {
//                 return;
//             }

//             // 调用支付API
//             payOrderFromDetail(orderId);
//         });
//     });
// }

// // 详情页支付函数
// function payOrderFromDetail(orderId) {
//     console.log('🔄 开始支付订单:', orderId);

//     const paymentMethod = 'wechat'; // 默认微信支付

//     // 显示加载中
//     const originalText = document.querySelector(`[data-order-id="${orderId}"]`).innerText;
//     document.querySelector(`[data-order-id="${orderId}"]`).innerText = '支付中...';
//     document.querySelector(`[data-order-id="${orderId}"]`).disabled = true;

//     fetch('/order/detail-pay/' + orderId, {
//         method: 'POST',
//         headers: {
//             'Content-Type': 'application/json',
//         },
//         body: JSON.stringify({
//             paymentMethod: paymentMethod
//         })
//     })
//         .then(response => {
//             if (!response.ok) {
//                 throw new Error('网络响应错误');
//             }
//             return response.json();
//         })
//         .then(data => {
//             console.log('💳 支付响应:', data);

//             if (data.success) {
//                 alert('支付成功！');
//                 // 跳转到支付成功页面或刷新当前页面
//                 if (data.redirectUrl) {
//                     window.location.href = data.redirectUrl;
//                 } else {
//                     window.location.reload();
//                 }
//             } else {
//                 alert('支付失败：' + data.message);
//                 // 恢复按钮状态
//                 document.querySelector(`[data-order-id="${orderId}"]`).innerText = originalText;
//                 document.querySelector(`[data-order-id="${orderId}"]`).disabled = false;
//             }
//         })
//         .catch(error => {
//             console.error('❌ 支付请求失败:', error);
//             alert('支付失败，请稍后重试');
//             // 恢复按钮状态
//             const button = document.querySelector(`[data-order-id="${orderId}"]`);
//             if (button) {
//                 button.innerText = originalText;
//                 button.disabled = false;
//             }
//         });
// }

// ==================== 初始化所有功能 ====================
// 在HTML中初始化
// document.addEventListener('DOMContentLoaded', function() {
//     console.log('🔄 页面加载完成，初始化所有功能...');

//     // 初始化支付按钮
//     initPayButton();

//     // 初始化修改配送时间按钮
//     initModifyTimeButton();

//     // 其他初始化代码...
// });

// // 初始化修改配送时间按钮（移动到HTML中）
// function initModifyTimeButton() {
//     const modifyTimeBtn = document.querySelector('.modify-time-btn');
//     if (modifyTimeBtn) {
//         console.log('✅ 找到修改配送时间按钮');

//         modifyTimeBtn.addEventListener('click', function() {
//             const orderId = this.getAttribute('data-order-id');
//             console.log('📅 打开配送时间修改模态框，订单ID:', orderId);

//             // 设置订单ID
//             document.getElementById('orderIdInput').value = orderId;

//             // 获取当前配送时间
//             const deliveryTimeElement = document.querySelector('.delivery-time');
//             if (deliveryTimeElement) {
//                 const currentTime = deliveryTimeElement.textContent.trim();
//                 console.log('🕐 当前配送时间:', currentTime);
//                 document.getElementById('newDeliveryTime').value = currentTime;
//             }

//             // 打开模态框
//             const modal = new bootstrap.Modal(document.getElementById('deliveryTimeModal'));
//             modal.show();
//         });
//     }
// }