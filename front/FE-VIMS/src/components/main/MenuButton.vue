<template>
  <div 
    class="menu-button"
    :style="{ backgroundColor: bgColor }"
    @click="$emit('click')"
  >
    <i v-if="title === 'New Meeting'" class="fa-regular fa-square-plus"></i>
    <i v-else-if="title === 'Join Meeting'" class="fa-regular fa-circle-right"></i>
    <h3>{{ title }}</h3>
    <p v-if="subtitle && title !== 'New Meeting' && title !== 'Join Meeting'">{{ subtitle }}</p>
  </div>
</template>

<script setup>
defineProps({
  title: {
    type: String,
    required: true
  },
  subtitle: {
    type: String,
    required: true
  },
  bgColor: {
    type: String,
    default: '#583ED2'
  }
})

defineEmits(['click'])
</script>

<style scoped>
.menu-button {
  padding: 2rem;
  border-radius: 12px;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
  color: white;
  text-align: center;
  min-height: 180px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 0.5rem;
}

.menu-button:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 25px rgba(0, 0, 0, 0.3);
}

.menu-button h3 {
  font-size: 1.8rem;
  font-weight: bold;
  margin: 0;
}

.menu-button p {
  font-size: 1rem;
  margin: 0;
  opacity: 0.9;
}

.menu-button i {
  font-size: 3rem;
  margin: 0;
  opacity: 0.9;
  color: white;
}
</style>