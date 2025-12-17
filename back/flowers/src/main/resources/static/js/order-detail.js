// order-detail.js订单详情页面

// ==================== 全局变量 ====================
let selectedFiles = []; // 存储选择的图片文件
let viewerImages = []; // 查看器图片数组
let viewerCurrentIndex = 0; // 当前查看的图片索引
let isViewerOpen = false; // 查看器是否打开
let currentReviewImages = [];
let currentReviewImageIndex = 0;
let paymentSettings = null; // 全局变量存储支付设置

let enabledPaymentMethods = {
    wechatPay: true,
    alipay: false,
    bankCard: false,
    cod: false
}; // 全局变量：启用的支付方式

// ==================== 页面初始化 ====================
document.addEventListener('DOMContentLoaded', function () {
    console.log('页面加载完成，初始化功能...');

    // 初始化改进的星星评分
    initImprovedStarRating();
    initCharCounters();
    setupEventListeners();

    // 为确认收货按钮绑定事件
    setupConfirmReceiptButton();

    // 修复再来一单按钮事件绑定
    setupReorderButtons();

    // 设置事件委托
    setupEventDelegation();

    // 修复评价图片点击事件
    fixReviewImageClicks();

    console.log('页面初始化完成');
});

// ==================== 修复再来一单按钮事件 ====================
function setupReorderButtons() {
    console.log('设置再来一单按钮事件...');

    // 移除所有再来一单按钮的 onclick 属性，改用事件委托
    const reorderButtons = document.querySelectorAll('.reorder-btn');
    reorderButtons.forEach(button => {
        button.removeAttribute('onclick');

        // 确保有 data-order-id 属性
        const onclickAttr = button.getAttribute('onclick');
        if (onclickAttr) {
            const match = onclickAttr.match(/reorder\(([^)]+)\)/);
            if (match) {
                const orderId = match[1].replace(/[\[\]]/g, '').trim();
                button.setAttribute('data-order-id', orderId);
            }
        }

        // 确保按钮有正确的文本
        button.innerHTML = '<i class="fas fa-redo me-2"></i>再来一单';

        console.log('修复按钮:', {
            orderId: button.getAttribute('data-order-id'),
            class: button.className,
            innerHTML: button.innerHTML
        });
    });

    console.log('找到的再来一单按钮数量:', reorderButtons.length);
}


// ==================== 修复评价图片点击事件 ====================
function fixReviewImageClicks() {
    // 使用事件委托处理评价图片点击
    document.addEventListener('click', function (e) {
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
        star.addEventListener('mouseenter', function (e) {
            const rating = parseInt(this.getAttribute('for').split('-')[1]);
            highlightStars(rating);
        });

        star.addEventListener('mouseleave', function (e) {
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
        input.addEventListener('change', function () {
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
    console.log('=== 取消订单调试信息 ===');
    console.log('订单ID:', orderId, '类型:', typeof orderId);

    // 验证订单ID
    orderId = parseInt(orderId);
    if (isNaN(orderId) || orderId <= 0) {
        alert('订单ID无效');
        console.error('无效的订单ID');
        return;
    }

    console.log('转换后的订单ID:', orderId);

    if (!confirm('确定要取消这个订单吗？取消后无法恢复。')) {
        console.log('用户取消操作');
        return;
    }

    console.log('开始发送取消请求...');

    // 显示加载状态
    showLoadingMessage('正在取消订单...');

    // 发送请求到三个参数的接口
    fetch('/order/cancel', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'X-Requested-With': 'XMLHttpRequest'
        },
        body: JSON.stringify({
            orderId: orderId,
            cancelReason: '用户取消',  // 默认原因
            cancelledBy: 'user'       // 添加操作人参数
        })
    })
        .then(response => {
            console.log('响应状态:', response.status, response.statusText);
            return response.json();
        })
        .then(data => {
            console.log('响应数据:', data);

            if (data.success) {
                showSuccessMessage('订单取消成功！2秒后返回订单列表');
                setTimeout(() => {
                    window.location.href = '/order/list';
                }, 2000);
            } else {
                alert('取消失败: ' + data.message);
            }
        })
        .catch(error => {
            console.error('请求失败:', error);
            alert('网络错误，请重试');
        });
}

/**
 * 显示加载消息
 */
function showLoadingMessage(message) {
    // 显示加载提示
    const loadingDiv = document.createElement('div');
    loadingDiv.className = 'alert alert-info';
    loadingDiv.style.cssText = 'position: fixed; top: 20px; right: 20px; z-index: 9999;';
    loadingDiv.innerHTML = `<i class="fas fa-spinner fa-spin me-2"></i>${message}`;
    document.body.appendChild(loadingDiv);

    // 3秒后自动移除
    setTimeout(() => {
        if (loadingDiv.parentNode) {
            loadingDiv.remove();
        }
    }, 3000);
}


/**
 * 再来一单
 */
function reorder(orderId) {
    console.log('=== 再来一单函数被调用 ===');
    console.log('订单ID:', orderId, '类型:', typeof orderId);

    // 验证订单ID
    orderId = parseInt(orderId);
    if (isNaN(orderId) || orderId <= 0) {
        console.error('无效的订单ID:', orderId);
        showMessage('订单ID无效', 'error');
        return;
    }

    console.log('转换后的订单ID:', orderId);

    // 检查订单状态，只有已完成、已评价、已取消的订单才能再来一单
    const orderStatusElement = document.querySelector('.status-label');
    const orderStatus = orderStatusElement ? orderStatusElement.textContent.trim() : '';

    console.log('订单状态:', orderStatus);

    const allowedStatuses = ['已完成', '已评价', '已取消'];
    if (!allowedStatuses.includes(orderStatus)) {
        showMessage('当前订单状态无法使用"再来一单"功能', 'error');
        return;
    }

    if (!confirm('确定要再次购买这个订单的商品吗？商品将添加到购物车。')) {
        console.log('用户取消操作');
        return;
    }

    // 找到被点击的按钮
    const reorderBtn = document.querySelector(`.reorder-btn[data-order-id="${orderId}"]`);
    const originalText = reorderBtn ? reorderBtn.innerHTML : '';

    // 显示加载提示
    if (reorderBtn) {
        reorderBtn.innerHTML = '<i class="fas fa-spinner fa-spin me-2"></i>处理中...';
        reorderBtn.disabled = true;
    }

    console.log('发送请求到: /order/reorder/' + orderId);

    // 获取CSRF令牌
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.getAttribute('content') ||
        document.querySelector('input[name="_csrf"]')?.value || '';

    // 发送请求
    fetch(`/order/reorder/${orderId}`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'X-CSRF-TOKEN': csrfToken
        },
        credentials: 'same-origin'  // 确保发送cookie
    })
        .then(response => {
            console.log('响应状态:', response.status, response.statusText);
            if (!response.ok) {
                throw new Error(`HTTP错误: ${response.status}`);
            }
            return response.json();
        })
        .then(data => {
            console.log('再来一单响应:', data);

            if (reorderBtn && originalText) {
                reorderBtn.innerHTML = originalText;
                reorderBtn.disabled = false;
            }

            if (data.success) {
                showMessage(data.message || '商品已成功添加到购物车', 'success');

                // 可选：显示购物车数量更新
                updateCartCount(data.cartCount || 0);

                // 可选：跳转到购物车页面
                if (confirm('商品已添加到购物车，是否现在去查看？')) {
                    window.location.href = '/cart';
                }
            } else {
                showMessage(data.message || '再来一单失败', 'error');
            }
        })
        .catch(error => {
            console.error('再来一单错误:', error);

            if (reorderBtn && originalText) {
                reorderBtn.innerHTML = originalText;
                reorderBtn.disabled = false;
            }

            showMessage('再来一单失败: ' + error.message, 'error');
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
    console.log('confirmReceipt 函数被调用，订单ID:', orderId);
    completeOrder(orderId);
}

// 更新订单状态显示
function updateOrderStatus(orderId) {
    // 更新订单状态为已支付
    const statusElement = document.querySelector('.status-label');
    if (statusElement) {
        statusElement.textContent = '已支付';

        // 更新状态卡片样式
        const statusCard = document.querySelector('.status-card');
        if (statusCard) {
            statusCard.className = statusCard.className.replace(/status-\S+/, 'status-已支付');
        }
    }

    // 隐藏支付按钮
    document.querySelectorAll('.pay-order-btn').forEach(button => {
        button.style.display = 'none';
    });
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

        reader.onload = function (e) {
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
            removeBtn.onclick = function (e) {
                e.stopPropagation();
                removeImage(index);
            };

            // 点击预览 - 修复这里，确保传递正确的索引
            previewItem.onclick = function () {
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
            reader.onload = function (e) {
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
        modalContent.addEventListener('click', function (e) {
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
        img.onload = function () {
            viewerImage.src = viewerImages[viewerCurrentIndex];
            imageCounter.textContent = `${viewerCurrentIndex + 1}/${viewerImages.length}`;

            // 图片加载完成后淡入
            setTimeout(() => {
                viewerImage.style.opacity = '1';
                imageLoader.classList.remove('active');
            }, 100);
        };

        img.onerror = function () {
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

    switch (e.key) {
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

// 防止重复提交
let isSubmitting = false;

function safeButtonClick(func, ...args) {
    console.log('🔒 safeButtonClick被调用，函数:', func.name, '参数:', args);

    if (isSubmitting) {
        console.log('⏳ 正在提交中，请稍候...');
        showMessage('正在处理中，请稍候...', 'warning');
        return;
    }

    isSubmitting = true;
    console.log('🔄 设置isSubmitting为true');

    try {
        // 执行原始函数
        return func.apply(this, args);
    } catch (error) {
        console.error('❌ 函数执行出错:', error);
        throw error;
    } finally {
        // 3秒后重置提交状态
        setTimeout(() => {
            isSubmitting = false;
            console.log('🔄 重置isSubmitting为false');
        }, 3000);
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


// ==================== 事件委托处理按钮点击 ====================

/**
 * 事件委托处理按钮点击
 */
function setupButtonEventDelegation() {
    document.addEventListener('click', function (e) {
        const button = e.target.closest('[data-action]');
        if (!button) return;

        const action = button.getAttribute('data-action');
        const orderId = button.getAttribute('data-order-id') ||
            button.closest('[data-order-id]')?.getAttribute('data-order-id');

        console.log('按钮点击:', action, '订单ID:', orderId);

        switch (action) {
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

        // 移除任何现有的 onclick 属性
        confirmReceiptBtn.removeAttribute('onclick');

        // 添加新的事件监听器
        confirmReceiptBtn.addEventListener('click', function (e) {
            e.preventDefault();
            e.stopPropagation();
            completeOrder(orderId);
        });

        console.log('测试：可在控制台输入 completeOrder(' + orderId + ') 测试功能');
    }
}

/**
 * 事件委托处理所有按钮点击
 */
function setupEventDelegation() {
    document.addEventListener('click', function (e) {
        console.log('点击事件:', e.target);

        // 处理再来一单按钮
        const reorderButton = e.target.closest('.reorder-btn');
        if (reorderButton) {
            e.preventDefault();
            e.stopPropagation();

            const orderId = reorderButton.getAttribute('data-order-id');

            console.log('事件委托捕获到再来一单点击:', {
                button: reorderButton,
                orderId: orderId,
                buttonHTML: reorderButton.outerHTML,
                event: e
            });

            if (orderId) {
                console.log('调用 reorder 函数，订单ID:', orderId);
                reorder(orderId);
            } else {
                console.error('按钮没有 data-order-id 属性');
                console.log('按钮详细信息:', reorderButton);
                alert('无法获取订单信息，请刷新页面重试');
            }
            return;
        }
    });
}

// ==================== 页面加载时初始化 ====================
document.addEventListener('DOMContentLoaded', function () {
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

document.addEventListener('DOMContentLoaded', function () {
    console.log('🔄 页面加载完成，开始初始化支付功能...');

    // 加载支付设置
    loadPaymentSettings().then(() => {
        // 初始化支付按钮
        initPayButton();
    }).catch(error => {
        console.error('加载支付设置失败:', error);
        // 使用默认支付方式
        initPayButton();
    });

});

document.addEventListener('DOMContentLoaded', function () {
    console.log('🔄 页面加载完成，开始初始化支付功能...');

    // 初始化支付按钮（异步）
    setTimeout(async () => {
        await initPayButton();
    }, 100);

});

document.addEventListener('DOMContentLoaded', function () {
    console.log('🔄 页面加载完成，开始初始化配送时间修改功能...');

    // 查找修改配送时间按钮
    const modifyTimeBtn = document.querySelector('.modify-time-btn');
    console.log('🔍 修改配送时间按钮:', modifyTimeBtn);

    if (modifyTimeBtn) {
        modifyTimeBtn.addEventListener('click', function () {
            const orderId = this.getAttribute('data-order-id');
            console.log('📅 点击修改配送时间按钮，订单ID:', orderId);

            // 打开模态框
            const modal = new bootstrap.Modal(document.getElementById('deliveryTimeModal'));
            modal.show();

            // 加载当前配送时间
            loadCurrentDeliveryTime(orderId);
        });
    } else {
        console.warn('⚠️ 没有找到修改配送时间按钮！检查HTML中是否有class="modify-time-btn"的按钮');
    }

    // 2. 确认修改按钮事件
    const confirmModifyBtn = document.getElementById('confirmModifyBtn');
    if (confirmModifyBtn) {
        confirmModifyBtn.addEventListener('click', function () {
            const orderId = document.getElementById('orderIdInput').value;
            const newDeliveryTime = document.getElementById('newDeliveryTime').value;

            if (!newDeliveryTime) {
                alert('请选择新的配送时间');
                return;
            }

            console.log('📅 提交修改配送时间，订单ID:', orderId, '新时间:', newDeliveryTime);

            // 调用API修改配送时间
            updateDeliveryTime(orderId, newDeliveryTime);
        });
    }
});

document.addEventListener('DOMContentLoaded', async function () {
    console.log('💰 初始化支付功能...');

    // 1. 加载支付设置
    await loadPaymentSettings();

    // 2. 初始化支付按钮
    initPayButtons();
});
// ==================== 配送时间修改功能 ====================
// 注意：以下函数已经移动到HTML中的内联脚本中，这里注释掉以避免重复

// 加载当前配送时间
function loadCurrentDeliveryTime(orderId) {
    console.log('📋 加载当前配送时间，订单ID:', orderId);

    // 从页面获取当前配送时间
    const deliveryTimeElement = document.querySelector('.delivery-time-info');
    if (deliveryTimeElement) {
        const currentTime = deliveryTimeElement.textContent.trim();
        console.log('🕐 当前配送时间:', currentTime);

        // 设置订单ID
        document.getElementById('orderIdInput').value = orderId;

        // 设置默认时间
        if (currentTime) {
            document.getElementById('newDeliveryTime').value = currentTime;
        }
    }
}

// 更新配送时间
function updateDeliveryTime(orderId, newDeliveryTime) {
    console.log('🔄 开始更新配送时间...');

    // 首先检查是否可以修改
    checkCanModifyTime(orderId, newDeliveryTime)
        .then(canModify => {
            if (!canModify) {
                alert('当前时间无法修改配送时间');
                return;
            }

            // 获取预订ID
            const reservationId = document.querySelector('.reservation-id')?.textContent?.trim() || '';

            // 调用API
            fetch(`/order/reservation/${reservationId}/update-delivery-time`, {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                },
                body: JSON.stringify({
                    deliveryTime: newDeliveryTime
                })
            })
                .then(response => response.json())
                .then(data => {
                    if (data.success) {
                        alert('配送时间修改成功！');
                        location.reload(); // 刷新页面
                    } else {
                        alert('修改失败：' + data.message);
                    }
                })
                .catch(error => {
                    console.error('❌ 修改配送时间失败:', error);
                    alert('修改失败，请稍后重试');
                });
        });
}

// 检查是否可以修改时间（移动到HTML中）
function checkCanModifyTime(orderId, currentTime) {
    return fetch(`/order/check-modify-time/${orderId}`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify({
            currentTime: currentTime
        })
    })
        .then(response => response.json())
        .then(data => {
            console.log('⏰ 检查结果:', data);
            return data.canModify || false;
        })
        .catch(error => {
            console.error('❌ 检查时间失败:', error);
            return false;
        });
}

// ==================== 立即支付功能 ====================

// 初始化支付按钮
async function initPayButton() {
    console.log('💰 初始化支付功能...');

    const payButtons = document.querySelectorAll('.pay-order-btn');
    if (payButtons.length === 0) {
        console.log('❌ 没有找到支付按钮');
        return;
    }

    try {
        // 获取启用的支付方式
        const enabledMethods = await getEnabledPaymentMethods();
        const enabledCount = Object.keys(enabledMethods).length;

        console.log('📊 可用的支付方式:', enabledMethods, '数量:', enabledCount);

        if (enabledCount === 0) {
            // 没有可用的支付方式
            console.log('⚠️ 没有可用的支付方式');
            payButtons.forEach(button => {
                button.disabled = true;
                button.innerHTML = '<i class="fas fa-ban me-2"></i>暂无支付方式';
                button.title = '当前没有可用的支付方式';
            });
            return;
        }

        payButtons.forEach(button => {
            const orderId = button.getAttribute('data-order-id');

            // 检查订单状态
            const orderStatus = getOrderStatus();
            if (orderStatus !== '待支付') {
                button.style.display = 'none';
                return;
            }

            button.addEventListener('click', async function (e) {
                e.preventDefault();
                e.stopPropagation();

                console.log('💳 点击支付按钮，订单ID:', orderId);

                if (!orderId) {
                    showErrorMessage('订单ID无效');
                    return;
                }

                // 获取最新的支付设置（避免缓存问题）
                const currentEnabledMethods = await getEnabledPaymentMethods();
                const currentEnabledCount = Object.keys(currentEnabledMethods).length;

                if (currentEnabledCount === 0) {
                    showErrorMessage('当前没有可用的支付方式，请联系客服');
                    return;
                }

                // 如果只有一个启用的支付方式，直接使用
                if (currentEnabledCount === 1) {
                    const singleMethod = Object.keys(currentEnabledMethods)[0];
                    const methodName = getPaymentMethodName(singleMethod);

                    if (confirm(`确定使用${methodName}支付吗？`)) {
                        processPayment(orderId, singleMethod);
                    }
                    return;
                }

                // 多个支付方式，显示选择弹窗
                showPaymentMethodSelection(orderId, currentEnabledMethods);
            });
        });

    } catch (error) {
        console.error('初始化支付按钮失败:', error);
        showErrorMessage('支付功能初始化失败，请刷新页面重试');
    }
}

// 详情页支付函数
function payOrderFromDetail(orderId) {
    console.log('🔄 开始支付订单:', orderId);

    const paymentMethod = 'wechat'; // 默认微信支付

    // 显示加载中
    const originalText = document.querySelector(`[data-order-id="${orderId}"]`).innerText;
    document.querySelector(`[data-order-id="${orderId}"]`).innerText = '支付中...';
    document.querySelector(`[data-order-id="${orderId}"]`).disabled = true;

    fetch('/order/detail-pay/' + orderId, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify({
            paymentMethod: paymentMethod
        })
    })
        .then(response => {
            if (!response.ok) {
                throw new Error('网络响应错误');
            }
            return response.json();
        })
        .then(data => {
            console.log('💳 支付响应:', data);

            if (data.success) {
                alert('支付成功！');
                // 跳转到支付成功页面或刷新当前页面
                if (data.redirectUrl) {
                    window.location.href = data.redirectUrl;
                } else {
                    window.location.reload();
                }
            } else {
                alert('支付失败：' + data.message);
                // 恢复按钮状态
                document.querySelector(`[data-order-id="${orderId}"]`).innerText = originalText;
                document.querySelector(`[data-order-id="${orderId}"]`).disabled = false;
            }
        })
        .catch(error => {
            console.error('❌ 支付请求失败:', error);
            alert('支付失败，请稍后重试');
            // 恢复按钮状态
            const button = document.querySelector(`[data-order-id="${orderId}"]`);
            if (button) {
                button.innerText = originalText;
                button.disabled = false;
            }
        });
}

// ==================== 初始化所有功能 ====================
document.addEventListener('DOMContentLoaded', function () {
    console.log('🔄 页面加载完成，初始化所有功能...');

    // 初始化支付按钮
    initPayButton();

    // 初始化修改配送时间按钮
    initModifyTimeButton();

    // 其他初始化代码...
});

// 初始化修改配送时间按钮
function initModifyTimeButton() {
    const modifyTimeBtn = document.querySelector('.modify-time-btn');
    if (modifyTimeBtn) {
        console.log('✅ 找到修改配送时间按钮');

        modifyTimeBtn.addEventListener('click', function () {
            const orderId = this.getAttribute('data-order-id');
            console.log('📅 打开配送时间修改模态框，订单ID:', orderId);

            // 设置订单ID
            document.getElementById('orderIdInput').value = orderId;

            // 获取当前配送时间
            const deliveryTimeElement = document.querySelector('.delivery-time');
            if (deliveryTimeElement) {
                const currentTime = deliveryTimeElement.textContent.trim();
                console.log('🕐 当前配送时间:', currentTime);
                document.getElementById('newDeliveryTime').value = currentTime;
            }

            // 打开模态框
            const modal = new bootstrap.Modal(document.getElementById('deliveryTimeModal'));
            modal.show();
        });
    }
}

// 获取启用的支付方式
async function getEnabledPaymentMethods() {
    try {
        console.log('🔄 从服务器获取启用的支付方式...');
        const response = await fetch('/api/payment/enabled-methods', {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
            },
            credentials: 'include'
        });

        if (response.ok) {
            const data = await response.json();
            console.log('📊 服务器返回的支付设置:', data);

            if (data.success && data.data) {
                // 只返回启用的支付方式
                const enabledMethods = {};
                for (const [method, enabled] of Object.entries(data.data)) {
                    if (enabled === true) {
                        enabledMethods[method] = true;
                    }
                }
                console.log('✅ 启用的支付方式:', enabledMethods);
                return enabledMethods;
            } else {
                console.warn('⚠️ 获取支付设置失败，使用默认设置');
                return getDefaultEnabledPaymentSettings();
            }
        } else {
            console.warn('⚠️ 获取支付设置请求失败，使用默认设置');
            return getDefaultEnabledPaymentSettings();
        }
    } catch (error) {
        console.error('❌ 获取支付方式失败:', error);
        return getDefaultEnabledPaymentSettings();
    }
}

// 默认支付设置
function getDefaultPaymentSettings() {
    return {
        wechatPay: true,
        alipay: false,
        bankCard: false,
        cod: false
    };
}

// 生成支付方式HTML
function generatePaymentMethodsHtml(enabledMethods) {
    console.log('🎨 生成支付方式HTML，启用的方式:', enabledMethods);

    let html = '';

    // 支付方式配置（按推荐顺序排序）
    const paymentMethods = [
        {
            id: 'wechatPay',
            name: '微信支付',
            icon: 'fab fa-weixin',
            color: 'text-success',
            desc: '使用微信扫码支付',
            recommended: true
        },
        {
            id: 'alipay',
            name: '支付宝',
            icon: 'fab fa-alipay',
            color: 'text-primary',
            desc: '使用支付宝支付',
            recommended: true
        },
        {
            id: 'bankCard',
            name: '银行卡支付',
            icon: 'fas fa-credit-card',
            color: 'text-info',
            desc: '支持各大银行储蓄卡、信用卡',
            recommended: false
        },
        {
            id: 'cod',
            name: '货到付款',
            icon: 'fas fa-money-bill-wave',
            color: 'text-success',
            desc: '收货时现金支付',
            recommended: false
        }
    ];

    // 首先显示推荐的支付方式
    paymentMethods
        .filter(method => method.recommended && enabledMethods[method.id] === true)
        .forEach(method => {
            html += createPaymentMethodItemHtml(method, true);
        });

    // 然后显示其他支付方式
    paymentMethods
        .filter(method => !method.recommended && enabledMethods[method.id] === true)
        .forEach(method => {
            html += createPaymentMethodItemHtml(method, false);
        });

    // 如果没有启用的支付方式
    if (html === '') {
        html = `
        <div class="alert alert-warning mb-0">
            <div class="d-flex align-items-center">
                <i class="fas fa-exclamation-triangle fs-4 me-3"></i>
                <div>
                    <h6 class="mb-1">当前没有可用的支付方式</h6>
                    <p class="mb-0 small">请联系客服或稍后再试</p>
                </div>
            </div>
        </div>
        `;

        // 禁用确认支付按钮
        setTimeout(() => {
            const confirmBtn = document.getElementById('confirmPaymentBtn');
            if (confirmBtn) {
                confirmBtn.disabled = true;
                confirmBtn.innerHTML = '<i class="fas fa-ban me-2"></i>无可用支付方式';
            }
        }, 100);
    }

    return html;
}

// 创建单个支付方式HTML项
function createPaymentMethodItemHtml(method, isRecommended) {
    const recommendedBadge = isRecommended ?
        '<span class="badge bg-success badge-sm ms-2">推荐</span>' : '';

    return `
    <div class="payment-method-item" data-method="${method.id}">
        <div class="form-check mb-0">
            <input class="form-check-input" type="radio" name="paymentMethod" 
                   id="${method.id}Radio" value="${method.id}" ${isRecommended ? 'checked' : ''}>
            <label class="form-check-label w-100" for="${method.id}Radio">
                <div class="d-flex align-items-center">
                    <div class="flex-shrink-0">
                        <i class="${method.icon} ${method.color} me-3 fs-4"></i>
                    </div>
                    <div class="flex-grow-1">
                        <div class="d-flex align-items-center">
                            <div class="payment-method-name">${method.name}</div>
                            ${recommendedBadge}
                        </div>
                        <div class="payment-method-desc small text-muted">${method.desc}</div>
                    </div>
                    <div class="flex-shrink-0">
                        <i class="fas fa-check-circle text-success payment-check-icon" 
                           style="opacity: ${isRecommended ? '1' : '0'};"></i>
                    </div>
                </div>
            </label>
        </div>
    </div>
    `;
}

// 执行支付
async function processPayment(orderId, paymentMethod) {
    console.log(`🔄 开始支付订单: ${orderId}, 支付方式: ${paymentMethod}`);

    // 显示加载中
    const button = document.getElementById('payButton_' + orderId) ||
        document.querySelector('.pay-order-btn[data-order-id="' + orderId + '"]');

    if (!button) {
        showErrorMessage('支付按钮未找到');
        return;
    }

    const originalText = button.innerHTML;
    const originalDisabled = button.disabled;

    button.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>支付中...';
    button.disabled = true;

    try {
        // 显示支付处理中的提示
        showPaymentProcessingMessage(paymentMethod);

        // 发送支付请求
        const response = await fetch('/order/pay', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                paymentMethod: paymentMethod,
                orderId: orderId
            })
        });

        const data = await response.json();
        console.log('💳 支付响应:', data);

        if (data.success) {
            const methodName = getPaymentMethodName(paymentMethod);

            // 显示成功消息
            showSuccessMessageWithIcon(
                `${methodName}支付成功！`,
                paymentMethod === 'wechatPay' ? 'fab fa-weixin' :
                    paymentMethod === 'alipay' ? 'fab fa-alipay' :
                        paymentMethod === 'bankCard' ? 'fas fa-credit-card' :
                            'fas fa-money-bill-wave'
            );

            // 处理不同支付方式的结果
            handlePaymentResult(data, paymentMethod);

            // 更新订单状态显示
            updateOrderStatusAfterPayment(orderId, data.status);

            // 关闭支付方式选择模态框（如果打开着）
            const modal = bootstrap.Modal.getInstance(document.getElementById('paymentMethodModal'));
            if (modal) {
                modal.hide();
            }

        } else {
            showErrorMessage(`支付失败：${data.message}`);
            // 恢复按钮状态
            button.innerHTML = originalText;
            button.disabled = originalDisabled;
        }
    } catch (error) {
        console.error('❌ 支付请求失败:', error);
        showErrorMessage('支付失败，网络连接异常，请稍后重试');
        // 恢复按钮状态
        button.innerHTML = originalText;
        button.disabled = originalDisabled;
    }
}

// 显示带图标的消息
function showSuccessMessageWithIcon(message, iconClass) {
    const messageDiv = document.createElement('div');
    messageDiv.className = 'floating-message alert alert-success alert-dismissible fade show';
    messageDiv.style.cssText = `
        position: fixed;
        top: 20px;
        right: 20px;
        z-index: 9999;
        min-width: 300px;
        border-radius: 12px;
        border-left: 4px solid #28a745;
    `;

    messageDiv.innerHTML = `
        <div class="d-flex align-items-center">
            <i class="${iconClass} fs-4 me-3"></i>
            <div class="flex-grow-1">
                <strong>支付成功！</strong><br>
                <small>${message}</small>
            </div>
            <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
        </div>
    `;

    document.body.appendChild(messageDiv);

    // 5秒后自动移除
    setTimeout(() => {
        if (messageDiv.parentNode) {
            messageDiv.remove();
        }
    }, 5000);
}

// 更新支付后的订单状态
function updateOrderStatusAfterPayment(orderId, newStatus) {
    const statusElement = document.querySelector('.status-label');
    if (statusElement && newStatus) {
        statusElement.textContent = newStatus;

        // 更新状态卡片样式
        const statusCard = document.querySelector('.status-card');
        if (statusCard) {
            // 移除所有状态类
            statusCard.className = statusCard.className.replace(/status-\S+/g, '');
            // 添加新状态类
            statusCard.classList.add('status-card', 'status-' + newStatus);
        }

        // 隐藏支付按钮
        document.querySelectorAll('.pay-order-btn').forEach(button => {
            button.style.display = 'none';
        });
    }
}

// 处理支付结果
function handlePaymentResult(data, paymentMethod) {
    switch (paymentMethod) {
        case 'wechatPay':
            if (data.qrCode) {
                showWechatQRCode(data.qrCode);
            }
            break;
        case 'alipay':
            if (data.paymentUrl) {
                window.location.href = data.paymentUrl;
            }
            break;
        case 'bankCard':
            // 显示银行卡支付成功提示
            showBankCardSuccessMessage(data.message || '银行卡支付成功');
            break;
        case 'cod':
            // 显示货到付款确认提示
            showCODSuccessMessage(data.message || '已选择货到付款，请准备好现金');
            break;
    }
}

// 显示支付方式选择弹窗
function showPaymentMethodSelection(orderId, enabledMethods) {
    console.log('📊 显示支付方式选择，可用方式:', enabledMethods);

    // 检查启用的支付方式数量
    const enabledCount = Object.values(enabledMethods).filter(v => v === true).length;

    if (enabledCount === 0) {
        showErrorMessage('当前没有可用的支付方式');
        return;
    }

    // 如果只有一个启用的支付方式，直接使用该方式
    if (enabledCount === 1) {
        let selectedMethod = '';
        for (const [method, enabled] of Object.entries(enabledMethods)) {
            if (enabled) {
                selectedMethod = method;
                break;
            }
        }

        if (selectedMethod) {
            const methodName = getPaymentMethodName(selectedMethod);
            if (confirm(`确定使用${methodName}支付吗？`)) {
                processPayment(orderId, selectedMethod);
            }
            return;
        }
    }

    // 创建支付方式选择模态框
    const modalHtml = `
    <div class="modal fade" id="paymentMethodModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content">
                <div class="modal-header">
                    <h5 class="modal-title">
                        <i class="fas fa-credit-card me-2"></i>选择支付方式
                        <small class="text-muted ms-2">(${enabledCount}种可用)</small>
                    </h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
                </div>
                <div class="modal-body">
                    <div class="payment-methods-list" id="paymentMethodsList">
                        ${generatePaymentMethodsHtml(enabledMethods)}
                    </div>
                    
                    <!-- 支付安全提示 -->
                    <div class="alert alert-info mt-3 mb-0 py-2 small">
                        <i class="fas fa-shield-alt me-1"></i>
                        支付过程全程加密，保障您的资金安全
                    </div>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">
                        <i class="fas fa-times me-2"></i>取消
                    </button>
                    <button type="button" class="btn btn-primary" id="confirmPaymentBtn" disabled>
                        <i class="fas fa-check me-2"></i>确认支付
                    </button>
                </div>
            </div>
        </div>
    </div>
    `;

    // 移除现有的模态框
    const existingModal = document.getElementById('paymentMethodModal');
    if (existingModal) {
        existingModal.remove();
    }

    // 添加模态框
    document.body.insertAdjacentHTML('beforeend', modalHtml);

    // 显示模态框
    const modal = new bootstrap.Modal(document.getElementById('paymentMethodModal'));
    modal.show();

    // 初始化支付方式选择
    initPaymentMethodSelection(orderId);
}

// 初始化支付方式选择
function initPaymentMethodSelection(orderId) {
    const paymentRadios = document.querySelectorAll('input[name="paymentMethod"]');
    const confirmBtn = document.getElementById('confirmPaymentBtn');

    // 监听支付方式选择
    paymentRadios.forEach(radio => {
        radio.addEventListener('change', function () {
            if (this.checked) {
                confirmBtn.disabled = false;

                // 显示选中效果
                document.querySelectorAll('.payment-method-item').forEach(item => {
                    item.classList.remove('selected');
                    const checkIcon = item.querySelector('.payment-check-icon');
                    if (checkIcon) {
                        checkIcon.style.opacity = '0';
                    }
                });

                const parentItem = this.closest('.payment-method-item');
                if (parentItem) {
                    parentItem.classList.add('selected');
                    const checkIcon = parentItem.querySelector('.payment-check-icon');
                    if (checkIcon) {
                        checkIcon.style.opacity = '1';
                    }
                }
            }
        });
    });

    // 确认支付按钮点击事件
    confirmBtn.addEventListener('click', function () {
        const selectedMethod = document.querySelector('input[name="paymentMethod"]:checked');

        if (!selectedMethod) {
            alert('请选择支付方式');
            return;
        }

        const paymentMethod = selectedMethod.value;
        console.log(`💳 选择支付方式: ${paymentMethod}, 订单ID: ${orderId}`);

        // 关闭模态框
        const modal = bootstrap.Modal.getInstance(document.getElementById('paymentMethodModal'));
        modal.hide();

        // 执行支付
        processPayment(orderId, paymentMethod);
    });
}

// 显示微信支付二维码
function showWechatQRCode(qrCodeUrl) {
    const qrCodeHtml = `
    <div class="modal fade" id="wechatQRCodeModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content">
                <div class="modal-header">
                    <h5 class="modal-title">微信扫码支付</h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
                </div>
                <div class="modal-body text-center">
                    <img src="${qrCodeUrl}" alt="微信支付二维码" class="img-fluid mb-3" style="max-width: 250px;">
                    <p class="text-muted">请使用微信扫一扫扫描二维码完成支付</p>
                    <div class="spinner-border text-primary" role="status">
                        <span class="visually-hidden">等待支付...</span>
                    </div>
                    <p class="mt-2 small">支付成功后页面将自动刷新</p>
                </div>
            </div>
        </div>
    </div>
    `;

    // 移除现有的模态框
    const existingModal = document.getElementById('wechatQRCodeModal');
    if (existingModal) {
        existingModal.remove();
    }

    // 添加模态框
    document.body.insertAdjacentHTML('beforeend', qrCodeHtml);

    // 显示模态框
    const modal = new bootstrap.Modal(document.getElementById('wechatQRCodeModal'));
    modal.show();

    // 开始轮询支付状态
    startPaymentStatusPolling();
}

// 开始轮询支付状态
function startPaymentStatusPolling() {
    let pollingCount = 0;
    const maxPollingCount = 60; // 最多轮询60次（约3分钟）

    const intervalId = setInterval(async () => {
        pollingCount++;

        if (pollingCount > maxPollingCount) {
            clearInterval(intervalId);
            showErrorMessage('支付超时，请检查支付状态');
            return;
        }

        try {
            // 这里应该调用检查支付状态的接口
            // 实际实现需要根据您的后端接口调整
            const response = await fetch('/api/payment/check-status', {
                method: 'GET',
                headers: {
                    'Content-Type': 'application/json',
                }
            });

            if (response.ok) {
                const data = await response.json();
                if (data.success && data.data.paid) {
                    clearInterval(intervalId);
                    showSuccessMessage('支付成功！');

                    // 关闭二维码模态框
                    const modal = bootstrap.Modal.getInstance(document.getElementById('wechatQRCodeModal'));
                    if (modal) {
                        modal.hide();
                    }

                    // 刷新页面
                    setTimeout(() => {
                        location.reload();
                    }, 1000);
                }
            }
        } catch (error) {
            console.error('轮询支付状态失败:', error);
        }
    }, 3000); // 每3秒轮询一次
}

// 加载支付设置
async function loadPaymentSettings() {
    try {
        const response = await fetch('/api/payment/enabled-methods');
        if (response.ok) {
            const data = await response.json();
            enabledPaymentMethods = data;
            console.log('📊 支付设置加载成功:', enabledPaymentMethods);
        }
    } catch (error) {
        console.error('加载支付设置失败，使用默认设置:', error);
    }
}

// 检查是否有启用的支付方式
function hasEnabledPaymentMethods() {
    if (!paymentSettings) return false;

    return Object.values(paymentSettings).some(value => value === true);
}

// 获取启用的支付方式数量
function getEnabledPaymentCount() {
    if (!paymentSettings) return 0;

    return Object.values(paymentSettings).filter(value => value === true).length;
}

// 显示无支付方式提示
function showNoPaymentMethodMessage() {
    const actionButtons = document.querySelector('.action-buttons');
    if (actionButtons) {
        const messageDiv = document.createElement('div');
        messageDiv.className = 'alert alert-warning mt-3';
        messageDiv.innerHTML = `
            <i class="fas fa-exclamation-triangle me-2"></i>
            当前没有可用的支付方式，请联系客服或稍后再试
        `;
        actionButtons.parentNode.insertBefore(messageDiv, actionButtons.nextSibling);
    }
}

// 获取支付方式的中文名称
function getPaymentMethodName(method) {
    const methodNames = {
        'wechat': '微信支付',
        'alipay': '支付宝',
        'bankCard': '银行卡',
        'cod': '货到付款',
        'paypal': 'PayPal',
        'applePay': 'Apple Pay'
    };
    return methodNames[method] || method;
}

// 显示支付处理中的消息
function showPaymentProcessingMessage(paymentMethod) {
    const messageDiv = document.createElement('div');
    messageDiv.className = 'alert alert-info alert-dismissible fade show';
    messageDiv.style.cssText = `
        position: fixed;
        top: 20px;
        right: 20px;
        z-index: 9999;
        min-width: 300px;
    `;
    messageDiv.innerHTML = `
        <i class="fas fa-spinner fa-spin me-2"></i>
        正在处理${getPaymentMethodName(paymentMethod)}支付，请稍候...
    `;

    document.body.appendChild(messageDiv);

    // 5秒后自动移除
    setTimeout(() => {
        if (messageDiv.parentNode) {
            messageDiv.remove();
        }
    }, 5000);
}

// 显示银行卡支付对话框
function showBankCardPaymentDialog(paymentData) {
    const dialogHtml = `
    <div class="modal fade" id="bankCardPaymentModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content">
                <div class="modal-header">
                    <h5 class="modal-title">
                        <i class="fas fa-credit-card me-2"></i>银行卡支付
                    </h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
                </div>
                <div class="modal-body text-center">
                    <div class="mb-4">
                        <i class="fas fa-lock fa-3x text-success mb-3"></i>
                        <h5>安全支付环境</h5>
                        <p class="text-muted">支付过程全程加密，保障您的资金安全</p>
                    </div>
                    
                    <div class="alert alert-success">
                        <div class="d-flex justify-content-between align-items-center">
                            <span>支付金额：</span>
                            <span class="fw-bold">¥${paymentData.amount || '0.00'}</span>
                        </div>
                        <div class="d-flex justify-content-between align-items-center mt-2">
                            <span>订单号：</span>
                            <span class="text-muted small">${paymentData.orderNumber || ''}</span>
                        </div>
                    </div>
                    
                    <div class="mt-4">
                        <div class="spinner-border text-primary mb-3" role="status">
                            <span class="visually-hidden">处理中...</span>
                        </div>
                        <p>正在处理支付请求...</p>
                    </div>
                </div>
                <div class="modal-footer justify-content-center">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal" onclick="cancelBankCardPayment()">
                        <i class="fas fa-times me-2"></i>取消支付
                    </button>
                </div>
            </div>
        </div>
    </div>
    `;

    // 移除现有的模态框
    const existingModal = document.getElementById('bankCardPaymentModal');
    if (existingModal) {
        existingModal.remove();
    }

    // 添加模态框
    document.body.insertAdjacentHTML('beforeend', dialogHtml);

    // 显示模态框
    const modal = new bootstrap.Modal(document.getElementById('bankCardPaymentModal'));
    modal.show();

    // 模拟支付处理
    simulateBankCardPayment();
}

// 模拟银行卡支付处理
function simulateBankCardPayment() {
    setTimeout(() => {
        const modal = bootstrap.Modal.getInstance(document.getElementById('bankCardPaymentModal'));
        if (modal) {
            modal.hide();
        }

        // 显示支付成功
        showSuccessMessage('银行卡支付成功！');

        // 刷新页面
        setTimeout(() => location.reload(), 1500);
    }, 3000); // 3秒后模拟支付完成
}

// 取消银行卡支付
function cancelBankCardPayment() {
    showErrorMessage('支付已取消');

    // 恢复支付按钮状态
    const button = document.querySelector('.pay-order-btn');
    if (button) {
        button.innerHTML = '<i class="fas fa-credit-card me-2"></i>立即支付';
        button.disabled = false;
    }
}

// 添加一个函数来实时检查支付方式是否可用
async function checkPaymentMethodsAvailability() {
    try {
        const response = await fetch('/api/payment/enabled-methods', {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
            },
            credentials: 'include'
        });

        if (response.ok) {
            const data = await response.json();
            if (data.success && data.data) {
                const enabledCount = Object.keys(data.data).length;

                // 更新页面上的支付按钮状态
                const payButtons = document.querySelectorAll('.pay-order-btn');
                payButtons.forEach(button => {
                    if (enabledCount === 0) {
                        button.disabled = true;
                        button.innerHTML = '<i class="fas fa-ban me-2"></i>暂无支付方式';
                        button.title = '当前没有可用的支付方式';
                    } else {
                        button.disabled = false;
                        button.innerHTML = '<i class="fas fa-credit-card me-2"></i>立即支付';
                        button.title = '点击选择支付方式';
                    }
                });

                return enabledCount;
            }
        }
        return 0;
    } catch (error) {
        console.error('检查支付方式可用性失败:', error);
        return 0;
    }
}

// 页面加载时检查支付方式
document.addEventListener('DOMContentLoaded', function () {
    console.log('🔄 页面加载完成，检查支付方式...');

    // 延迟检查，确保其他元素已加载
    setTimeout(() => {
        checkPaymentMethodsAvailability();
    }, 500);
});

// 定期检查支付方式（每5分钟）
setInterval(() => {
    console.log('⏰ 定期检查支付方式可用性...');
    checkPaymentMethodsAvailability();
}, 5 * 60 * 1000);

// 初始化支付按钮（简化版）
function initPayButtons() {
    const payButtons = document.querySelectorAll('.pay-order-btn');

    if (payButtons.length === 0) {
        console.warn('未找到支付按钮');
        return;
    }

    // 检查是否有启用的支付方式
    const enabledCount = Object.values(enabledPaymentMethods).filter(v => v).length;

    if (enabledCount === 0) {
        // 没有启用的支付方式，禁用所有支付按钮
        payButtons.forEach(btn => {
            btn.disabled = true;
            btn.innerHTML = '<i class="fas fa-ban me-2"></i>支付方式不可用';
            btn.title = '请联系客服';
        });
        showMessage('当前没有可用的支付方式，请联系客服', 'warning');
        return;
    }

    payButtons.forEach(btn => {
        const orderId = btn.getAttribute('data-order-id');
        btn.onclick = function (e) {
            e.preventDefault();
            handlePaymentClick(orderId);
        };
    });
}

// 处理支付点击
function handlePaymentClick(orderId) {
    if (!orderId) {
        showMessage('订单ID无效', 'error');
        return;
    }

    // 检查订单状态
    const status = getOrderStatus();
    if (status !== '待支付') {
        showMessage('订单状态无法支付', 'error');
        return;
    }

    // 显示支付方式选择
    showPaymentOptions(orderId);
}

// 显示支付方式选择
function showPaymentOptions(orderId) {
    // 创建选择弹窗
    const modalHtml = `
    <div class="modal fade" id="paymentModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content">
                <div class="modal-header">
                    <h5 class="modal-title">选择支付方式</h5>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" onclick="closePaymentModal()"></button>
                </div>
                <div class="modal-body">
                    ${generatePaymentOptionsHtml()}
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-secondary" data-bs-dismiss="modal" onclick="closePaymentModal()">取消支付</button>
                    <button type="button" class="btn btn-primary" id="confirmPayBtn" onclick="processSelectedPayment('${orderId}')">确认支付</button>
                </div>
            </div>
        </div>
    </div>`;

    // 移除旧的模态框
    const oldModal = document.getElementById('paymentModal');
    if (oldModal) oldModal.remove();

    // 添加新模态框
    document.body.insertAdjacentHTML('beforeend', modalHtml);

    // 显示模态框
    const modal = new bootstrap.Modal(document.getElementById('paymentModal'));
    modal.show();

    // 添加键盘ESC关闭功能
    document.addEventListener('keydown', function handleEsc(e) {
        if (e.key === 'Escape') {
            closePaymentModal();
            document.removeEventListener('keydown', handleEsc);
        }
    });
}

// 关闭支付模态框
function closePaymentModal() {
    const modal = bootstrap.Modal.getInstance(document.getElementById('paymentModal'));
    if (modal) {
        modal.hide();
        setTimeout(() => {
            const modalElement = document.getElementById('paymentModal');
            if (modalElement && modalElement.parentNode) {
                modalElement.parentNode.removeChild(modalElement);
            }
        }, 300);
    }
}


// 生成支付选项HTML
function generatePaymentOptionsHtml() {
    const options = [
        {id: 'wechatPay', name: '微信支付', icon: 'fab fa-weixin', color: 'success'},
        {id: 'alipay', name: '支付宝', icon: 'fab fa-alipay', color: 'primary'},
        {id: 'bankCard', name: '银行卡', icon: 'fas fa-credit-card', color: 'info'},
        {id: 'cod', name: '货到付款', icon: 'fas fa-money-bill-wave', color: 'warning'}
    ];

    let html = '<div class="payment-options">';

    options.forEach(option => {
        if (enabledPaymentMethods[option.id]) {
            html += `
            <div class="form-check payment-option">
                <input class="form-check-input" type="radio" name="paymentMethod" 
                       id="${option.id}" value="${option.id}" ${option.id === 'wechatPay' ? 'checked' : ''}>
                <label class="form-check-label w-100" for="${option.id}">
                    <i class="${option.icon} text-${option.color} me-3"></i>
                    ${option.name}
                </label>
            </div>
            `;
        }
    });

    html += '</div>';

    // 如果没有启用的支付方式
    if (html === '<div class="payment-options"></div>') {
        html = `
        <div class="alert alert-warning">
            <i class="fas fa-exclamation-triangle me-2"></i>
            当前没有可用的支付方式，请联系客服
        </div>`;
    }

    return html;
}

// 处理选中的支付方式
function processSelectedPayment(orderId) {
    const selectedMethod = document.querySelector('input[name="paymentMethod"]:checked');

    if (!selectedMethod) {
        showMessage('请选择支付方式', 'error');
        return;
    }

    const paymentMethod = selectedMethod.value;

    // 关闭模态框
    const modal = bootstrap.Modal.getInstance(document.getElementById('paymentModal'));
    if (modal) modal.hide();

    // 执行支付
    executePayment(orderId, paymentMethod);
}

// 执行支付
async function executePayment(orderId, paymentMethod) {
    const button = document.getElementById('payButton_' + orderId) ||
        document.querySelector('.pay-order-btn[data-order-id="' + orderId + '"]');

    if (!button) {
        showMessage('支付按钮未找到', 'error');
        return;
    }

    // 关闭模态框
    closePaymentModal();

    // 保存原始状态
    const originalText = button.innerHTML;
    button.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>支付中...';
    button.disabled = true;

    try {
        // 发送支付请求
        const response = await fetch('/order/pay', {
            method: 'POST',
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({
                orderId: orderId,
                paymentMethod: paymentMethod
            })
        });

        const data = await response.json();

        if (data.success) {
            showMessage('支付成功！', 'success');
            // 刷新页面
            setTimeout(() => location.reload(), 1500);
        } else {
            showMessage(`支付失败: ${data.message}`, 'error');
            // 恢复按钮
            button.innerHTML = originalText;
            button.disabled = false;
        }
    } catch (error) {
        console.error('支付请求失败:', error);
        showMessage('支付失败，请重试', 'error');
        // 恢复按钮
        button.innerHTML = originalText;
        button.disabled = false;
    }
}

// 辅助函数：获取订单状态
function getOrderStatus() {
    const statusElement = document.querySelector('.status-label');
    return statusElement ? statusElement.textContent.trim() : '';
}

// 显示消息函数
function showMessage(message, type = "info") {
    const messageContainer = document.getElementById('messageContainer');
    if (!messageContainer) return;

    const alertClass = type === "success" ? "alert-success" :
        type === "error" ? "alert-danger" : "alert-info";

    const alertDiv = document.createElement('div');
    alertDiv.className = `alert ${alertClass} alert-dismissible fade show message-alert`;
    alertDiv.innerHTML = `
        ${type === "success" ? '<i class="fas fa-check-circle me-2"></i>' :
        type === "error" ? '<i class="fas fa-exclamation-circle me-2"></i>' :
            '<i class="fas fa-info-circle me-2"></i>'}
        ${message}
        <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
    `;

    messageContainer.appendChild(alertDiv);

    // 3秒后自动消失（错误消息保留时间长一些）
    setTimeout(() => {
        if (alertDiv.parentNode) {
            const bsAlert = new bootstrap.Alert(alertDiv);
            bsAlert.close();
        }
    }, type === "error" ? 5000 : 3000);
}

function completeOrder(orderId) {
    console.log('completeOrder 函数被调用，订单ID:', orderId);

    if (!orderId || isNaN(orderId) || orderId <= 0) {
        showErrorMessage('订单ID无效');
        return;
    }

    if (!confirm('确认收到商品了吗？确认后将无法撤销。')) {
        return;
    }

    // 显示加载状态
    const confirmBtn = document.querySelector(`#confirmReceiptBtn, .confirm-receipt-btn[data-order-id="${orderId}"]`);
    if (confirmBtn) {
        const originalText = confirmBtn.innerHTML;
        confirmBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>处理中...';
        confirmBtn.disabled = true;
    }

    // 发送确认收货请求（与 order-list 页面相同的接口）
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
                throw new Error('网络响应错误');
            }
            return response.json();
        })
        .then(data => {
            if (data.success) {
                // 显示简单成功消息
                const message = data.message || '确认收货成功！订单状态已更新为已完成。';
                alert(message);

                // ✅ 重要：刷新页面以显示新的按钮状态
                setTimeout(() => {
                    location.reload();
                }, 1500);
            } else {
                const errorMsg = data.message || '确认收货失败';
                alert(errorMsg);
                // 恢复按钮状态
                if (confirmBtn) {
                    confirmBtn.innerHTML = originalText;
                    confirmBtn.disabled = false;
                }
            }
        })
        .catch(error => {
            console.error('确认收货请求失败:', error);
            alert('操作失败: ' + error.message);
            // 恢复按钮状态
            if (confirmBtn) {
                confirmBtn.innerHTML = originalText;
                confirmBtn.disabled = false;
            }
        });
}

// ==================== 取消订单功能 ====================
// 取消原因配置

let currentCancelOrderId = null;
const CANCEL_REASONS = [
    {value: 'change_mind', name: '我不想买了', icon: 'fas fa-times-circle'},
    {value: 'info_error', name: '信息填写错误', icon: 'fas fa-edit'},
    {value: 'reorder', name: '重新下单', icon: 'fas fa-redo'},
    {value: 'price_issue', name: '商品价格不合适', icon: 'fas fa-tag'},
    {value: 'delivery_time', name: '配送时间不合适', icon: 'fas fa-clock'},
    {value: 'found_better', name: '找到更好的选择', icon: 'fas fa-thumbs-up'},
    {value: 'payment_issue', name: '支付遇到问题', icon: 'fas fa-credit-card'},
    {value: 'other', name: '其他原因', icon: 'fas fa-ellipsis-h'}
];

/**
 * 显示取消订单模态框
 */
function showCancelModal(orderId) {
    console.log("显示取消订单模态框，订单ID:", orderId);

    currentCancelOrderId = orderId;

    // 设置订单ID到隐藏字段
    const orderIdInput = document.getElementById('cancelOrderId');
    if (orderIdInput) {
        orderIdInput.value = orderId;
    } else {
        console.error("找不到 cancelOrderId 元素");
    }

    // 重置表单
    const reasonSelect = document.getElementById('cancelReasonSelect');
    const reasonText = document.getElementById('cancelReasonText');
    if (reasonSelect) reasonSelect.value = '';
    if (reasonText) reasonText.value = '';

    // 显示模态框
    const modalElement = document.getElementById('cancelModal');
    if (modalElement) {
        const modal = new bootstrap.Modal(modalElement);
        modal.show();
    } else {
        console.error("找不到 cancelModal 元素");
        alert("系统错误，请刷新页面");
    }
}

/**
 * 确认取消订单（从模态框调用）
 */
function confirmCancelOrder() {
    console.log("确认取消订单函数被调用");

    try {
        // 获取表单数据
        const reasonSelect = document.getElementById('cancelReasonSelect');
        const reasonText = document.getElementById('cancelReasonText');

        if (!reasonSelect || !reasonText || !orderIdInput) {
            console.error("找不到表单元素");
            alert("系统错误，请刷新页面");
            return;
        }

        const orderId = orderIdInput.value || currentCancelOrderId;
        if (!orderId) {
            alert("无法获取订单ID");
            return;
        }

        let cancelReason = reasonSelect.value;

        // ✅ 修复：获取选中选项的显示文本，而不是value值
        if (reasonSelect.options[reasonSelect.selectedIndex]) {
            cancelReason = reasonSelect.options[reasonSelect.selectedIndex].text;
        }

        // 检查是否选择了原因
        if (!cancelReason || cancelReason === "请选择取消原因") {
            alert("请选择取消原因");
            reasonSelect.focus();
            return;
        }

        // ✅ 修复：如果是"其他原因"，获取文本框内容
        if (cancelReason === "其他原因") {
            const otherReason = reasonText.value.trim();
            if (!otherReason) {
                alert("请输入取消原因");
                reasonText.focus();
                return;
            }
            cancelReason = otherReason;
        }

        // ✅ 修复：组合详细说明
        const details = reasonText.value.trim();
        if (details && details !== '' && !cancelReason.includes(details)) {
            // 如果用户输入了详细说明，且详细说明不在原因中，则组合
            cancelReason = cancelReason + "：" + details;
        }

        console.log("准备取消订单，参数：", { orderId, cancelReason });

        // 显示确认对话框
        if (!confirm(`确定要取消订单 ${orderId} 吗？\n原因：${cancelReason}\n\n取消后订单将无法恢复。`)) {
            return;
        }

        // 发送取消请求
        submitCancelOrder(orderId, cancelReason);

    } catch (error) {
        console.error("确认取消订单时发生错误:", error);
        alert("操作失败：" + error.message);
    }
}

/**
 * 提交取消订单请求
 */
function submitCancelOrder(orderId, cancelReason) {
    console.log("提交取消请求，订单ID:", orderId, "原因:", cancelReason);

    // 显示加载状态
    const confirmBtn = document.querySelector('#cancelModal .btn-danger');
    if (confirmBtn) {
        const originalHtml = confirmBtn.innerHTML;
        confirmBtn.disabled = true;
        confirmBtn.innerHTML = '<i class="fas fa-spinner fa-spin me-2"></i>处理中...';

        // 在请求结束后恢复按钮状态
        const restoreButton = function() {
            confirmBtn.disabled = false;
            confirmBtn.innerHTML = originalHtml;
        };

        // 发送请求
        fetch('/order/cancel-simple', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                orderId: orderId,
                reason: cancelReason
            })
        })
            .then(response => {
                console.log("响应状态:", response.status);
                if (!response.ok) {
                    throw new Error(`HTTP错误: ${response.status}`);
                }
                return response.json();
            })
            .then(data => {
                console.log("取消订单响应:", data);

                restoreButton();

                if (data.success) {
                    // 关闭模态框
                    const modalElement = document.getElementById('cancelModal');
                    if (modalElement) {
                        const modal = bootstrap.Modal.getInstance(modalElement);
                        if (modal) {
                            modal.hide();
                        }
                    }

                    // 显示成功消息
                    showMessage(data.message || "订单取消成功", "success");

                    // 延迟刷新页面
                    setTimeout(() => {
                        window.location.reload();
                    }, 1500);
                } else {
                    // 显示错误消息
                    showMessage(data.message || "订单取消失败", "error");
                }
            })
            .catch(error => {
                console.error("取消订单请求失败:", error);
                restoreButton();
                showMessage("网络请求失败，请检查网络连接", "error");
            });
    } else {
        // 如果没有找到按钮，直接发送请求
        fetch('/order/cancel-simple', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                orderId: orderId,
                reason: cancelReason
            })
        })
            .then(response => response.json())
            .then(data => {
                if (data.success) {
                    showMessage("订单取消成功", "success");
                    setTimeout(() => {
                        window.location.reload();
                    }, 1500);
                } else {
                    showMessage(data.message || "订单取消失败", "error");
                }
            })
            .catch(error => {
                console.error("请求失败:", error);
                showMessage("网络请求失败，请检查网络连接", "error");
            });
    }
}

/**
 * 页面加载时初始化取消功能
 */
function initCancelFunctionality() {
    console.log("初始化取消功能...");

    // 检查取消模态框是否存在
    const cancelModal = document.getElementById('cancelModal');
    if (!cancelModal) {
        console.error("找不到取消模态框，HTML中可能没有这个元素");
        return;
    }

    // 监听模态框关闭事件
    cancelModal.addEventListener('hidden.bs.modal', function() {
        console.log("取消模态框已关闭");
        currentCancelOrderId = null;

        // 重置表单
        const reasonSelect = document.getElementById('cancelReasonSelect');
        const reasonText = document.getElementById('cancelReasonText');
        if (reasonSelect) reasonSelect.value = '';
        if (reasonText) reasonText.value = '';
    });

    // 监听取消原因选择变化
    const reasonSelect = document.getElementById('cancelReasonSelect');
    if (reasonSelect) {
        reasonSelect.addEventListener('change', function() {
            console.log("取消原因选择变化:", this.value);
        });
    }

    // 检查所有取消按钮
    const cancelButtons = document.querySelectorAll('[onclick*="showCancelModal"]');
    console.log("找到的取消按钮数量:", cancelButtons.length);

    // 检查取消相关元素
    console.log("取消相关元素检查:");
    console.log("- cancelReasonSelect:", document.getElementById('cancelReasonSelect'));
    console.log("- cancelReasonText:", document.getElementById('cancelReasonText'));
    console.log("- cancelOrderId:", document.getElementById('cancelOrderId'));
    console.log("- cancelModal:", document.getElementById('cancelModal'));
}

/**
 * 检查订单是否可以取消
 */
async function checkOrderCancelable(orderId) {
    try {
        const response = await fetch(`/order/${orderId}/cancel-check`, {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
                'X-Requested-With': 'XMLHttpRequest'
            },
            credentials: 'include'
        });

        const data = await response.json();

        if (data.success) {
            if (data.canCancel) {
                return true;
            } else {
                alert(data.message || '当前订单无法取消');
                return false;
            }
        } else {
            alert(data.message || '检查失败');
            return false;
        }
    } catch (error) {
        console.error('检查订单可取消状态失败:', error);
        alert('网络错误，请重试');
        return false;
    }
}

/**
 * 更新取消按钮状态
 */
function updateCancelButtonState() {
    const selectedReason = document.querySelector('input[name="cancelReason"]:checked');
    const confirmBtn = document.getElementById('confirmCancelBtn');

    if (selectedReason) {
        confirmBtn.disabled = false;
    } else {
        confirmBtn.disabled = true;
    }
}

/**
 * 初始化取消订单按钮（为所有取消按钮绑定事件）
 */
function initCancelButtons() {
    console.log('初始化取消订单按钮...');

    // 为订单详情页的按钮绑定事件
    const cancelButtons = document.querySelectorAll('[onclick*="cancelOrder"], [onclick*="showCancelModal"]');

    cancelButtons.forEach(button => {
        // 移除旧的onclick事件
        const oldOnclick = button.getAttribute('onclick');
        if (oldOnclick && oldOnclick.includes('cancelOrder')) {
            button.removeAttribute('onclick');

            // 从旧事件中提取订单ID
            const match = oldOnclick.match(/cancelOrder\(([^)]+)\)/);
            if (match) {
                const orderId = match[1].replace(/[\[\]]/g, '').trim();

                // 添加新的事件监听器
                button.addEventListener('click', function (e) {
                    e.preventDefault();
                    e.stopPropagation();
                    showCancelModal(orderId);
                });
            }
        }
    });

    // 为模态框的确认按钮绑定事件
    const confirmCancelBtn = document.getElementById('confirmCancelBtn');
    if (confirmCancelBtn) {
        confirmCancelBtn.addEventListener('click', function (e) {
            e.preventDefault();
            confirmCancelOrder();
        });
    }
}

// 发送取消请求的函数
function cancelOrderRequest(orderId, cancelReason) {
    // 显示加载中
    const submitBtn = document.querySelector('.cancel-order-btn');
    if (submitBtn) {
        submitBtn.disabled = true;
        submitBtn.innerHTML = '处理中...';
    }

    fetch('/order/cancel-simple', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        body: JSON.stringify({
            orderId: orderId,
            reason: cancelReason
        })
    })
        .then(response => {
            console.log("响应状态:", response.status);
            return response.json();
        })
        .then(data => {
            console.log("取消订单响应:", data);

            if (data.success) {
                alert(data.message || "订单取消成功");
                // 刷新页面或跳转
                setTimeout(() => {
                    window.location.reload();
                }, 1500);
            } else {
                alert(data.message || "订单取消失败");
                if (submitBtn) {
                    submitBtn.disabled = false;
                    submitBtn.innerHTML = '确认取消';
                }
            }
        })
        .catch(error => {
            console.error("请求失败:", error);
            alert("请求失败，请检查网络连接");
            if (submitBtn) {
                submitBtn.disabled = false;
                submitBtn.innerHTML = '确认取消';
            }
        });
}

/**
 * 显示取消成功消息
 */
function showCancelSuccessMessage(message) {
    const messageDiv = document.createElement('div');
    messageDiv.className = 'alert alert-success alert-dismissible fade show';
    messageDiv.style.cssText = `
        position: fixed;
        top: 20px;
        right: 20px;
        z-index: 9999;
        min-width: 300px;
        border-left: 4px solid #28a745;
        box-shadow: 0 4px 12px rgba(0,0,0,0.15);
    `;

    messageDiv.innerHTML = `
        <div class="d-flex align-items-center">
            <i class="fas fa-check-circle fs-4 me-3 text-success"></i>
            <div class="flex-grow-1">
                <strong>订单取消成功</strong><br>
                <small>${message}</small>
            </div>
            <button type="button" class="btn-close" onclick="this.parentElement.parentElement.remove()"></button>
        </div>
    `;

    document.body.appendChild(messageDiv);

    // 自动移除
    setTimeout(() => {
        if (messageDiv.parentNode) {
            messageDiv.remove();
        }
    }, 3000);
}

/**
 * 初始化取消订单功能
 */
function initCancelOrderFeatures() {
    console.log('初始化取消订单功能...');

    // 为取消按钮绑定事件
    document.addEventListener('click', function (e) {
        // 处理订单详情页的取消按钮
        if (e.target.closest('[onclick*="cancelOrder"]')) {
            e.preventDefault();
            e.stopPropagation();

            const button = e.target.closest('[onclick*="cancelOrder"]');
            const onclickAttr = button.getAttribute('onclick');
            const match = onclickAttr.match(/cancelOrder\(([^)]+)\)/);

            if (match) {
                const orderId = match[1].replace(/[\[\]]/g, '').trim();
                showCancelModal(orderId);
            }
        }

        // 处理订单列表页的取消按钮
        if (e.target.closest('[onclick*="showCancelModal"]')) {
            e.preventDefault();
            e.stopPropagation();

            const button = e.target.closest('[onclick*="showCancelModal"]');
            const onclickAttr = button.getAttribute('onclick');
            const match = onclickAttr.match(/showCancelModal\(([^)]+)\)/);

            if (match) {
                const orderId = match[1].replace(/[\[\]]/g, '').trim();
                showCancelModal(orderId);
            }
        }
    });

    // 为模态框确认按钮绑定事件
    const confirmCancelBtn = document.getElementById('confirmCancelBtn');
    if (confirmCancelBtn) {
        confirmCancelBtn.addEventListener('click', function (e) {
            e.preventDefault();
            confirmCancelOrder();
        });
    }

    // 为取消原因文本添加输入监听
    const cancelDetails = document.getElementById('cancelDetails');
    if (cancelDetails) {
        cancelDetails.addEventListener('input', function () {
            const count = this.value.length;
            const countElement = document.getElementById('cancelDetailsCount');
            if (countElement) {
                countElement.textContent = count;

                // 限制字数
                if (count > 200) {
                    this.value = this.value.substring(0, 200);
                    countElement.textContent = '200';
                }
            }
        });
    }
}

function showCancelDialog(orderId) {
    // 显示取消对话框
    document.getElementById('cancelDialog').style.display = 'block';
    // 保存订单ID
    window.currentOrderId = orderId;
}

function confirmCancel() {
    const orderId = window.currentOrderId;
    const reason = document.getElementById('cancelReason').value;
    const details = document.getElementById('cancelDetails').value;

    // 发送取消请求
    fetch('/order/cancel-simple', {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify({
            orderId: orderId,
            reason: reason,
            details: details
        })
    })
        .then(response => response.json())
        .then(data => {
            if (data.success) {
                alert('订单取消成功');
                location.reload(); // 刷新页面
            } else {
                alert('取消失败: ' + data.message);
            }
        })
        .catch(error => {
            alert('取消请求失败: ' + error);
        });
}

function hideCancelDialog() {
    document.getElementById('cancelDialog').style.display = 'none';
}

function getReasonText(reasonValue) {
    const reasonMap = {
        'change_mind': '我不想买了',
        'info_error': '信息填写错误',
        'reorder': '重新下单',
        'price_issue': '商品价格不合适',
        'delivery_time': '配送时间不合适',
        'other': '其他原因'
    };
    return reasonMap[reasonValue] || '用户取消';
}

// 点击遮罩层关闭对话框
document.getElementById('cancelDialogOverlay').addEventListener('click', hideCancelDialog)


// ==================== 页面初始化 ====================
document.addEventListener('DOMContentLoaded', function () {
    console.log('页面加载完成，初始化取消订单功能...');
    console.log("DOM已加载，初始化取消订单功能");
    console.log('初始化订单详情页取消功能');

    const cancelReasonSelect = document.getElementById('cancelReasonSelect');
    const otherReasonDiv = document.getElementById('otherReasonDiv');
    if (cancelReasonSelect) {
        cancelReasonSelect.addEventListener('change', function () {
            console.log("取消原因改变:", this.value);
            if (otherReasonDiv) {
                otherReasonDiv.style.display = this.value === 'other' ? 'block' : 'none';
            }
        });

    }
    // 绑定确认按钮事件
    const confirmBtn = document.querySelector('.cancel-confirm-btn');
    if (confirmBtn) {
        confirmBtn.addEventListener('click', confirmCancelOrder);

    }
    // 监听取消原因选择变化
    if (cancelReasonSelect) {
        cancelReasonSelect.addEventListener('change', function () {
            console.log("取消原因选择变化:", this.value);
        });
    }
    // 绑定模态框关闭事件
    const cancelModal = document.getElementById('cancelModal');
    if (cancelModal) {
        cancelModal.addEventListener('hidden.bs.modal', function () {
            console.log("取消模态框已关闭");
            currentCancelOrderId = null;

            // 重置表单
            if (cancelReasonSelect) {
                cancelReasonSelect.value = '';
            }
            const reasonText = document.getElementById('cancelReasonText');
            if (reasonText) {
                reasonText.value = '';
            }
        });
    }

    // 调试：检查所有取消相关的元素
    console.log("取消相关元素检查:");
    console.log("cancelReasonSelect:", document.getElementById('cancelReasonSelect'));
    console.log("cancelReasonText:", document.getElementById('cancelReasonText'));
    console.log("cancelOrderId:", document.getElementById('cancelOrderId'));

    // 检查所有带有showCancelModal的按钮
    const cancelButtons = document.querySelectorAll('[onclick*="showCancelModal"]');
    console.log("找到的取消按钮数量:", cancelButtons.length);
    cancelButtons.forEach((btn, index) => {
        console.log(`取消按钮 ${index}:`, btn.outerHTML);
    });

    // 检查是否有待取消的订单（如果有的话）
    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.has('cancel')) {
        const orderId = urlParams.get('orderId');
        if (orderId) {
            showCancelModal(orderId);
        }
    }
    // 初始化取消订单按钮
    initCancelButtons();

    // 初始化改进的星星评分
    initImprovedStarRating();
    initCharCounters();
    setupEventListeners();
    setupConfirmReceiptButton();
    setupButtonEventDelegation();
    fixReviewImageClicks();
    initCancelFunctionality();
    console.log('页面初始化完成');
    // 为取消原因文本添加输入监听
    const cancelDetails = document.getElementById('cancelDetails');
    if (cancelDetails) {
        cancelDetails.addEventListener('input', function () {
            const count = this.value.length;
            const countElement = document.getElementById('cancelDetailsCount');
            if (countElement) {
                countElement.textContent = count;

                // 限制字数
                if (count > 200) {
                    this.value = this.value.substring(0, 200);
                    countElement.textContent = '200';
                }
            }
        });
    }
});


// 在控制台测试再来一单功能
function testReorder(orderId) {
    console.log('=== 测试再来一单功能 ===');
    console.log('订单ID:', orderId);

    // 模拟点击按钮
    const button = document.querySelector(`[data-order-id="${orderId}"]`) ||
        document.querySelector('.reorder-btn');

    if (button) {
        console.log('找到按钮:', button);
        console.log('按钮的 data-order-id:', button.getAttribute('data-order-id'));

        // 模拟点击
        const clickEvent = new MouseEvent('click', {
            view: window,
            bubbles: true,
            cancelable: true
        });
        button.dispatchEvent(clickEvent);
    } else {
        console.error('没有找到再来一单按钮');

        // 查找所有按钮
        const allButtons = document.querySelectorAll('button');
        console.log('页面上所有按钮:', allButtons.length);
        allButtons.forEach((btn, index) => {
            console.log(`按钮 ${index}:`, {
                text: btn.textContent,
                class: btn.className,
                onclick: btn.onclick,
                dataset: btn.dataset
            });
        });
    }
}


